/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.permissions

import android.content.Context
import android.net.ConnectivityManager
import android.net.LinkAddress
import androidx.annotation.VisibleForTesting
import at.bitfire.davdroid.accounts.AccountId
import at.bitfire.davdroid.accounts.DbAccountId
import at.bitfire.davdroid.accounts.LegacyAccount
import at.bitfire.davdroid.db.AppDatabase
import at.bitfire.davdroid.db.Collection
import at.bitfire.davdroid.di.qualifier.IoDispatcher
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.net.Inet4Address
import java.net.InetAddress
import java.net.UnknownHostException
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LocalNetworkPermission @Inject constructor(
    @ApplicationContext private val context: Context,
    db: AppDatabase,
    private val connectivityManager: ConnectivityManager,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher
) {
    private val collectionDao = db.collectionDao()

    /**
     * Checks whether any collection in the database associated with [accountId] needs the local network permission.
     * Filters by the `sync` column of the collections, so it ignores disabled collections.
     *
     * @see at.bitfire.davdroid.db.CollectionDao.getAccountSyncCollections
     */
    suspend fun anyCollectionNeedsLocalNetworkPermission(accountId: AccountId): Boolean {
        // No need to ask for the permission if already granted
        if (isLocalNetworkPermissionGranted()) return false

        val dbAccountId = (accountId as? DbAccountId)?.id
        val accountName = (accountId as? LegacyAccount)?.androidAccount?.name

        // If there's at least one collection in the local network, we do need the permission
        return collectionDao.getAccountSyncCollections(dbAccountId, accountName).anyOnLocalNetwork()
    }

    /**
     * Checks whether any collection in the database needs the local network permission.
     * Filters by the `sync` column of the collections, so it ignores disabled collections.
     */
    suspend fun anyCollectionNeedsLocalNetworkPermission(): Boolean {
        // No need to ask for the permission if already granted
        if (isLocalNetworkPermissionGranted()) return false

        // If there's at least one collection in the local network, we do need the permission
        return collectionDao.getSyncCollections().anyOnLocalNetwork()
    }

    /**
     * Returns a flow that emits a boolean value based on whether any collection in the database needs the local network permission.
     * Filters by the `sync` column of the collections, so it ignores disabled collections.
     */
    fun anyCollectionNeedsLocalNetworkPermissionFlow(): Flow<Boolean> {
        // No need to ask for the permission if already granted
        if (isLocalNetworkPermissionGranted()) return flowOf(false)

        return collectionDao.getSyncCollectionsFlow().map { it.anyOnLocalNetwork() }
    }

    private fun isLocalNetworkPermissionGranted(): Boolean {
        // Local Network permission was added on SDK 37, so on older versions no need to check anything
        // ACCESS_LOCAL_NETWORK_PERMISSIONS is empty on older SDK, so we can just return true
        val permission = PermissionUtils.ACCESS_LOCAL_NETWORK_PERMISSIONS.firstOrNull() ?: return true
        // If the permission is already granted, we do not need to check the database
        return permission.isGranted(context)
    }

    private suspend fun List<Collection>.anyOnLocalNetwork() = this
        // Take only the hosts, which is the only relevant thing for us
        .map { it.url.host }
        // Remove duplicates by converting the list to a set
        .toSet()
        // Check whether any of them is on the local network
        .any { host -> isOnLocalNetwork(host) }

    /**
     * Whether Android considers connections to [host] as local network access, which requires the
     * `ACCESS_LOCAL_NETWORK` permission.
     *
     * Android doesn't provide an API for this check, so it mirrors the rules of the system
     * ([ConnectivityService](https://android.googlesource.com/platform/packages/modules/Connectivity/+/refs/tags/android-17.0.0_r1/service/src/com/android/server/ConnectivityService.java),
     * see `getEffectiveLocalPrefixes`): what is local depends on the currently connected networks,
     * not on the address alone.
     *
     * The result is only valid for the current network state. A server in a network which the
     * device is currently not connected to is not detected.
     *
     * @param host host name or IP address literal
     */
    @VisibleForTesting
    internal suspend fun isOnLocalNetwork(host: String): Boolean = withContext(ioDispatcher) {
        // mDNS names can't even be resolved without the permission
        if (host.removeSuffix(".").endsWith(".local", ignoreCase = true))
            return@withContext true

        val addresses = try {
            InetAddress.getAllByName(host)
        } catch (_: UnknownHostException) {
            return@withContext false
        }

        @Suppress("DEPRECATION")    // the replacement (network callbacks) doesn't fit a one-time check
        val onLinkPrefixes = connectivityManager.allNetworks
            .mapNotNull { network -> connectivityManager.getLinkProperties(network) }
            // Android doesn't restrict local network access on networks with a proxy
            .filter { linkProperties -> linkProperties.httpProxy == null }
            .flatMap { linkProperties -> linkProperties.linkAddresses }

        addresses.any { address ->
            onLinkPrefixes.any { linkAddress -> isInLocalPrefix(address, linkAddress) }
        }
    }

    /**
     * Whether [address] is in the on-link prefix of [linkAddress] and Android considers that
     * prefix to be local: every IPv6 prefix (even with global addresses), but only certain IPv4
     * ranges.
     */
    private fun isInLocalPrefix(address: InetAddress, linkAddress: LinkAddress): Boolean {
        val prefixLength = linkAddress.prefixLength
        if (prefixLength == 0 || !samePrefix(address, linkAddress.address, prefixLength))
            return false

        return linkAddress.address !is Inet4Address || IPV4_LOCAL_PREFIXES.any { [range, rangeLength] ->
            prefixLength >= rangeLength && samePrefix(linkAddress.address, range, rangeLength)
        }
    }

    /** Whether both addresses are of the same family and share the first [length] bits. */
    private fun samePrefix(first: InetAddress, second: InetAddress, length: Int): Boolean {
        val a = first.address
        val b = second.address
        return a.size == b.size && (0 until length).all { bit ->
            val mask = 0x80 shr (bit % 8)
            a[bit / 8].toInt() and mask == b[bit / 8].toInt() and mask
        }
    }

    private companion object {

        /** IPv4 ranges (address and prefix length) which Android may consider local */
        val IPV4_LOCAL_PREFIXES = listOf(
            "169.254.0.0" to 16,    // link-local
            "100.64.0.0" to 10,     // CGNAT
            "10.0.0.0" to 8,        // RFC 1918
            "172.16.0.0" to 12,     // RFC 1918
            "192.168.0.0" to 16     // RFC 1918
        ).map { [address, length] -> InetAddress.getByName(address) to length }

    }

}
