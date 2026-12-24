/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.permissions

import android.content.Context
import android.net.ConnectivityManager
import android.net.LinkAddress
import android.net.LinkProperties
import android.net.Network
import android.net.ProxyInfo
import app.cash.turbine.test
import at.bitfire.davdroid.accounts.DbAccountId
import at.bitfire.davdroid.db.AppDatabase
import at.bitfire.davdroid.db.Collection
import at.bitfire.davdroid.db.CollectionDao
import io.kotest.matchers.shouldBe
import io.ktor.http.Url
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.unmockkAll
import io.mockk.verify
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Test
import java.net.InetAddress

class LocalNetworkPermissionTest {

    private val context = mockk<Context>()
    private val connectivityManager = mockk<ConnectivityManager>()
    private val collectionDao = mockk<CollectionDao>()
    private val db = mockk<AppDatabase> {
        every { collectionDao() } returns this@LocalNetworkPermissionTest.collectionDao
    }

    private val localNetworkPermission = LocalNetworkPermission(
        context = context,
        db = db,
        connectivityManager = connectivityManager,
        ioDispatcher = Dispatchers.Unconfined
    )

    @After
    fun tearDown() {
        unmockkAll()
    }

    private fun collection(url: String) = mockk<Collection> {
        every { this@mockk.url } returns Url(url)
    }

    /** Sets up a sync collection which needs the permission, so that only the permission state decides. */
    private fun syncCollectionOnLocalNetwork() {
        connectedTo("192.168.1.20", 24)

        val collection = collection("https://192.168.1.5/dav/")
        every { collectionDao.getSyncCollectionsFlow() } returns flowOf(listOf(collection))
        coEvery { collectionDao.getAccountSyncCollections(1, null) } returns listOf(collection)
    }

    private fun permissionGranted() {
        val permission = mockk<RequiredPermission>()
        every { permission.isGranted(context) } returns true

        mockkObject(PermissionUtils)
        every { PermissionUtils.ACCESS_LOCAL_NETWORK_PERMISSIONS } returns listOf(permission)
    }

    private fun permissionDenied() {
        val permission = mockk<RequiredPermission>()
        every { permission.isGranted(context) } returns false

        mockkObject(PermissionUtils)
        every { PermissionUtils.ACCESS_LOCAL_NETWORK_PERMISSIONS } returns listOf(permission)
    }

    /** Before Android 17, there's no local network permission. */
    private fun noLocalNetworkPermission() {
        mockkObject(PermissionUtils)
        every { PermissionUtils.ACCESS_LOCAL_NETWORK_PERMISSIONS } returns emptyList()
    }

    @Suppress("DEPRECATION")
    private fun connectedTo(address: String, prefixLength: Int, proxy: ProxyInfo? = null) {
        val linkAddress = mockk<LinkAddress>()
        every { linkAddress.address } returns InetAddress.getByName(address)
        every { linkAddress.prefixLength } returns prefixLength

        val linkProperties = mockk<LinkProperties>()
        every { linkProperties.linkAddresses } returns listOf(linkAddress)
        every { linkProperties.httpProxy } returns proxy

        val network = mockk<Network>()
        every { connectivityManager.allNetworks } returns arrayOf(network)
        every { connectivityManager.getLinkProperties(network) } returns linkProperties
    }


    @Test
    fun `IPv4 address in the subnet of the device is local`() = runTest {
        connectedTo("192.168.1.20", 24)

        val result = localNetworkPermission.isOnLocalNetwork("192.168.1.5")

        result shouldBe true
    }

    @Test
    fun `private IPv4 address outside the subnet of the device is not local`() = runTest {
        connectedTo("192.168.1.20", 24)

        val result = localNetworkPermission.isOnLocalNetwork("192.168.2.5")

        result shouldBe false
    }

    @Test
    fun `address in a public IPv4 subnet of the device is not local`() = runTest {
        connectedTo("203.0.113.20", 24)

        val result = localNetworkPermission.isOnLocalNetwork("203.0.113.5")

        result shouldBe false
    }

    @Test
    fun `global IPv6 address in the subnet of the device is local`() = runTest {
        connectedTo("2001:db8:1:2::20", 64)

        val result = localNetworkPermission.isOnLocalNetwork("2001:db8:1:2::5")

        result shouldBe true
    }

    @Test
    fun `address in the subnet of a network with proxy is not local`() = runTest {
        connectedTo("192.168.1.20", 24, proxy = mockk())

        val result = localNetworkPermission.isOnLocalNetwork("192.168.1.5")

        result shouldBe false
    }

    @Test
    fun `mDNS host name is local`() = runTest {
        val result = localNetworkPermission.isOnLocalNetwork("nas.local")

        result shouldBe true
    }


    @Test
    fun `account needs no permission when it is already granted`() = runTest {
        syncCollectionOnLocalNetwork()
        permissionGranted()

        val result = localNetworkPermission.anyCollectionNeedsLocalNetworkPermission(DbAccountId(1))

        result shouldBe false
    }

    @Test
    fun `account needs no permission before Android 17`() = runTest {
        syncCollectionOnLocalNetwork()
        noLocalNetworkPermission()

        val result = localNetworkPermission.anyCollectionNeedsLocalNetworkPermission(DbAccountId(1))

        result shouldBe false
        coVerify(exactly = 0) { collectionDao.getAccountSyncCollections(any(), any()) }
    }


    @Test
    fun `flow follows changes of the sync collections`() = runTest {
        connectedTo("192.168.1.20", 24)
        permissionDenied()
        val collections = MutableStateFlow(listOf(collection("https://192.168.2.5/dav/")))
        every { collectionDao.getSyncCollectionsFlow() } returns collections

        localNetworkPermission.anyCollectionNeedsLocalNetworkPermissionFlow().test {
            awaitItem() shouldBe false

            collections.value = listOf(
                collection("https://192.168.2.5/dav/"),
                collection("https://192.168.1.5/dav/")
            )
            awaitItem() shouldBe true

            collections.value = emptyList()
            awaitItem() shouldBe false
        }
    }

    @Test
    fun `flow reports no need for the permission when it is already granted`() = runTest {
        syncCollectionOnLocalNetwork()
        permissionGranted()

        localNetworkPermission.anyCollectionNeedsLocalNetworkPermissionFlow().test {
            awaitItem() shouldBe false
            awaitComplete()
        }
        verify(exactly = 0) { collectionDao.getSyncCollectionsFlow() }
    }

    @Test
    fun `flow reports no need for the permission before Android 17`() = runTest {
        syncCollectionOnLocalNetwork()
        noLocalNetworkPermission()

        localNetworkPermission.anyCollectionNeedsLocalNetworkPermissionFlow().test {
            awaitItem() shouldBe false
            awaitComplete()
        }
        verify(exactly = 0) { collectionDao.getSyncCollectionsFlow() }
    }

}
