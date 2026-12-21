/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.permissions

import android.content.Context
import android.os.Build
import dagger.hilt.android.qualifiers.ApplicationContext
import io.ktor.client.network.sockets.ConnectTimeoutException
import io.ktor.http.Url
import java.net.ConnectException
import java.net.InetAddress
import java.net.NoRouteToHostException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.logging.Logger
import javax.inject.Inject

/**
 * Helps to find out whether the (runtime) local network permission is needed and missing.
 *
 * The permission is optional: most users only use remote servers and don't need to grant it.
 * So we only want to bother the user when there's an actual reason, i.e. when a sync failed
 * because a server on the local network couldn't be reached.
 *
 * Whether a host is "local" is decided without network access (only from the host name / IP
 * literal), so hosts that merely *resolve* to a local address are not detected.
 */
class LocalNetworkAccess @Inject constructor(
    @ApplicationContext private val context: Context,
    private val logger: Logger
) {

    /**
     * Whether the permission exists on this Android version and is not granted.
     */
    fun isPermissionMissing(): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.CINNAMON_BUN &&
        !PermissionUtils.havePermissions(context, PermissionUtils.ACCESS_LOCAL_NETWORK_PERMISSIONS)

    /**
     * Whether [exception] is likely caused by a missing local network permission:
     * the permission is missing, [exception] is a connectivity error and [url] (the server
     * that failed) is on the local network.
     */
    fun isLikelyBlocked(exception: Throwable, url: Url): Boolean {
        val blocked = isPermissionMissing() && isConnectivityError(exception) && isLocalHost(url)
        if (blocked)
            logger.info("Connectivity error for local server ${url.host}, but local network permission not granted")
        return blocked
    }


    companion object {

        /**
         * Whether the exception (or one of its causes) indicates that a host could not be reached.
         */
        fun isConnectivityError(exception: Throwable): Boolean =
            generateSequence(exception) { it.cause }
                .take(10)   // protect against cause loops
                .any {
                    it is ConnectTimeoutException ||
                    it is ConnectException ||
                    it is NoRouteToHostException ||
                    it is SocketTimeoutException ||
                    it is UnknownHostException
                }

        /**
         * Whether a host name or IP literal is (very likely) on the local network. Loopback is not
         * considered local network (no permission needed).
         *
         * Android doesn't document which addresses count as "local network" (the docs only say
         * "traffic to and from a local network address requires local network access permission"),
         * so this is a best-effort approximation: loopback is excluded; private (RFC 1918),
         * link-local and unique local (IPv6 fc00::/7) addresses, `.local`/`.lan`/`.home.arpa` names
         * and single-label host names are included. Carrier-grade NAT (100.64.0.0/10, e.g. Tailscale)
         * is deliberately not included because it's unclear whether the platform treats it as local.
         *
         * A wrong guess is harmless: it only decides whether the user is *asked* for the optional permission.
         *
         * Never performs DNS lookups.
         */
        fun isLocalHost(url: Url): Boolean = isLocalHost(url.host)

        fun isLocalHost(host: String): Boolean {
            val h = host.trim().removeSurrounding("[", "]").trimEnd('.').lowercase()
            if (h.isEmpty() || h == "localhost")
                return false

            parseIpLiteral(h)?.let { address ->
                return !address.isLoopbackAddress && (
                    address.isSiteLocalAddress ||
                    address.isLinkLocalAddress ||
                    isUniqueLocalIpv6(address)
                )
            }

            // not an IP address: mDNS / typical LAN names or single-label host names
            return h.endsWith(".local") ||
                   h.endsWith(".lan") ||
                   h.endsWith(".home.arpa") ||
                   !h.contains('.')
        }

        /** Parses IP literals only; returns null for host names (so that no DNS lookup is made). */
        private fun parseIpLiteral(host: String): InetAddress? {
            val isIpv4 = Regex("""\d{1,3}(\.\d{1,3}){3}""").matches(host)
            val isIpv6 = host.contains(':') && host.all { it.isDigit() || it in 'a'..'f' || it == ':' || it == '.' || it == '%' }
            if (!isIpv4 && !isIpv6)
                return null
            return try {
                InetAddress.getByName(host)
            } catch (_: Exception) {
                null
            }
        }

        /** fc00::/7 */
        private fun isUniqueLocalIpv6(address: InetAddress): Boolean {
            val b = address.address
            return b.size == 16 && (b[0].toInt() and 0xFE) == 0xFC
        }

    }

}
