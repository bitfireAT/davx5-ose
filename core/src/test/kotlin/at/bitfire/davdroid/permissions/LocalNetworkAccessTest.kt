/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.permissions

import io.kotest.matchers.shouldBe
import io.ktor.client.network.sockets.ConnectTimeoutException
import io.ktor.http.Url
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.io.IOException
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.logging.Logger

@RunWith(RobolectricTestRunner::class)
class LocalNetworkAccessTest {

    private fun access() = LocalNetworkAccess(
        context = RuntimeEnvironment.getApplication(),
        logger = Logger.getLogger(javaClass.name)
    )

    // isLocalHost()

    @Test
    fun `isLocalHost() accepts private and link-local IPv4 addresses`() {
        val hosts = listOf("10.0.0.1", "172.16.5.4", "172.31.255.255", "192.168.1.10", "169.254.1.1")

        val results = hosts.associateWith { LocalNetworkAccess.isLocalHost(it) }

        results.values.toSet() shouldBe setOf(true)
    }

    @Test
    fun `isLocalHost() rejects public and loopback IPv4 addresses`() {
        val hosts = listOf("8.8.8.8", "172.32.0.1", "100.64.0.1", "100.127.255.254", "192.169.0.1", "127.0.0.1")

        val results = hosts.associateWith { LocalNetworkAccess.isLocalHost(it) }

        results.values.toSet() shouldBe setOf(false)
    }

    @Test
    fun `isLocalHost() handles IPv6 literals`() {
        LocalNetworkAccess.isLocalHost("fd00::1") shouldBe true
        LocalNetworkAccess.isLocalHost("[fe80::1]") shouldBe true
        LocalNetworkAccess.isLocalHost("::1") shouldBe false
        LocalNetworkAccess.isLocalHost("2001:db8::1") shouldBe false
    }

    @Test
    fun `isLocalHost() accepts mDNS and single-label host names`() {
        LocalNetworkAccess.isLocalHost("nas.local") shouldBe true
        LocalNetworkAccess.isLocalHost("NAS.LOCAL.") shouldBe true
        LocalNetworkAccess.isLocalHost("router.lan") shouldBe true
        LocalNetworkAccess.isLocalHost("nas") shouldBe true
    }

    @Test
    fun `isLocalHost() rejects public host names and localhost`() {
        LocalNetworkAccess.isLocalHost("example.com") shouldBe false
        LocalNetworkAccess.isLocalHost("dav.example.local.example.com") shouldBe false
        LocalNetworkAccess.isLocalHost("localhost") shouldBe false
        LocalNetworkAccess.isLocalHost("") shouldBe false
    }


    // isConnectivityError()

    @Test
    fun `isConnectivityError() detects connectivity exceptions`() {
        val exceptions = listOf(
            ConnectException(),
            NoRouteToHostException(),
            SocketTimeoutException(),
            UnknownHostException(),
            ConnectTimeoutException("timeout")
        )

        val results = exceptions.map { LocalNetworkAccess.isConnectivityError(it) }

        results.toSet() shouldBe setOf(true)
    }

    @Test
    fun `isConnectivityError() finds exceptions in the cause chain`() {
        val exception = IOException("wrapped", ConnectException())

        LocalNetworkAccess.isConnectivityError(exception) shouldBe true
    }

    @Test
    fun `isConnectivityError() rejects other exceptions`() {
        LocalNetworkAccess.isConnectivityError(IOException("other")) shouldBe false
        LocalNetworkAccess.isConnectivityError(RuntimeException("boom")) shouldBe false
    }


    // isLikelyBlocked()

    @Test
    fun `isLikelyBlocked() is false if the permission isn't missing`() {
        // permission is not applicable in the test environment's SDK, so it's never "missing"
        val result = access().isLikelyBlocked(ConnectException(), Url("http://192.168.1.2/dav/"))

        result shouldBe false
    }

}
