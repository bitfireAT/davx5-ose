/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.network

import androidx.test.annotation.UiThreadTest
import at.bitfire.davdroid.MockEngineQueue
import at.bitfire.davdroid.MockEngineUtils.Default
import at.bitfire.davdroid.MockEngineUtils.basic
import at.bitfire.davdroid.ProductIds
import at.bitfire.davdroid.settings.Settings
import at.bitfire.davdroid.settings.SettingsManager
import dagger.hilt.android.testing.BindValue
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import io.kotest.assertions.ktor.client.shouldBeOK
import io.kotest.assertions.ktor.client.shouldHaveStatus
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.maps.shouldContainExactly
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.types.shouldBeInstanceOf
import io.ktor.client.engine.ProxyBuilder
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.okhttp.OkHttpEngine
import io.ktor.client.plugins.logging.LogLevel
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import io.ktor.http.Cookie
import io.ktor.http.HeadersBuilder
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.Url
import io.ktor.http.headers
import io.ktor.http.headersOf
import io.ktor.http.parseClientCookiesHeader
import io.ktor.http.renderSetCookieHeader
import io.mockk.every
import io.mockk.impl.annotations.MockK
import io.mockk.junit4.MockKRule
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.net.Proxy
import java.util.Locale
import java.util.logging.Handler
import java.util.logging.Level
import java.util.logging.LogRecord
import java.util.logging.Logger
import javax.inject.Inject

@HiltAndroidTest
class HttpClientBuilderTest {

    @get:Rule
    var hiltRule = HiltAndroidRule(this)

    @get:Rule
    val mockKRule = MockKRule(this)

    @Inject
    lateinit var httpClientBuilder: HttpClientBuilder

    @Inject
    lateinit var productIds: ProductIds

    @BindValue @MockK(relaxed = true)
    lateinit var settingsManager: SettingsManager

    @Before
    fun setUp() {
        hiltRule.inject()
    }


    @Test
    fun testBuild_CreatesWorkingClient() = runTest {
        val engine = MockEngine.basic("Some Content")

        val response = httpClientBuilder.build(engine).use { client ->
            client.get("https://example.com/")
        }

        response.shouldBeOK()
        response.bodyAsText() shouldBe "Some Content"
    }

    @Test
    fun testBuildProxy_System() = runTest {
        every { settingsManager.getInt(Settings.PROXY_TYPE) } returns Settings.PROXY_TYPE_SYSTEM

        val engine = httpClientBuilder.build().use { client -> client.engine }

        engine.shouldBeInstanceOf<OkHttpEngine>().config.proxy.shouldBeNull()
    }

    @Test
    fun testBuildProxy_None() = runTest {
        every { settingsManager.getInt(Settings.PROXY_TYPE) } returns Settings.PROXY_TYPE_NONE

        val engine = httpClientBuilder.build().use { client -> client.engine }

        engine.shouldBeInstanceOf<OkHttpEngine>().config.proxy shouldBe Proxy.NO_PROXY
    }

    @Test
    @UiThreadTest
    fun testBuildProxy_Http() {
        every { settingsManager.getInt(Settings.PROXY_TYPE) } returns Settings.PROXY_TYPE_HTTP
        every { settingsManager.getString(Settings.PROXY_HOST) } returns "proxy.example.com"
        every { settingsManager.getInt(Settings.PROXY_PORT) } returns 8080
        // ProxyBuilder.http requires Internet connection, so must not run on the main thread
        val expectedProxy = runBlocking(Dispatchers.IO) { ProxyBuilder.http(Url("http://proxy.example.com:8080")) }

        // HttpClientBuilder.build should be safe to run on the main thread. No network requests should be made
        val engine = httpClientBuilder.build().use { client -> client.engine }

        engine.shouldBeInstanceOf<OkHttpEngine>().config.proxy shouldBe expectedProxy
    }

    @Test
    @UiThreadTest
    fun testBuildProxy_Socks() {
        every { settingsManager.getInt(Settings.PROXY_TYPE) } returns Settings.PROXY_TYPE_SOCKS
        every { settingsManager.getString(Settings.PROXY_HOST) } returns "proxy.example.com"
        every { settingsManager.getInt(Settings.PROXY_PORT) } returns 1080
        // ProxyBuilder.socks requires Internet connection, so must not run on the main thread
        val expectedProxy = runBlocking(Dispatchers.IO) { ProxyBuilder.socks("proxy.example.com", 1080) }

        // HttpClientBuilder.build should be safe to run on the main thread. No network requests should be made
        val engine = httpClientBuilder.build().use { client -> client.engine }

        engine.shouldBeInstanceOf<OkHttpEngine>().config.proxy shouldBe expectedProxy
    }

    @Test
    fun testCookies() = runTest {
        val url = "https://example.com/test"
        val queue = MockEngineQueue()
            // Enqueue a "cookie send" request
            .enqueue(
                headers = headers {
                    cookie(Cookie("cookie1", "1", path = "/"))
                    cookie(Cookie("cookie2", "2"))
                }
            )
            // Enqueue an expired cookie send request
            .enqueue(
                headers = headers {
                    cookie(Cookie("cookie1", "1a", path = "/", maxAge = 0))
                    cookie(Cookie("cookie2", "2a"))
                }
            )
            // Enqueue a blank default response
            .enqueue()

        // Cookies are handled by Ktor's HttpCookies plugin (AcceptAllCookiesStorage)
        httpClientBuilder.build(queue.engine).use { client ->
            repeat(3) { client.get(url) }
        }

        queue.engine.requestHistory[0].headers[HttpHeaders.Cookie].shouldBeNull()
        // cookie should be sent with second request
        parseClientCookiesHeader(queue.engine.requestHistory[1].headers[HttpHeaders.Cookie].shouldNotBeNull()).let { cookies ->
            cookies shouldContainExactly mapOf("cookie1" to "1", "cookie2" to "2")
        }
        // second response let first cookie expire and overwrote second cookie
        parseClientCookiesHeader(queue.engine.requestHistory[2].headers[HttpHeaders.Cookie].shouldNotBeNull()).let { cookies ->
            cookies shouldContainExactly mapOf("cookie2" to "2a")
        }
    }

    @Test
    fun testDefaultRequest_SetsUserAgentAndAcceptLanguage() = runTest {
        val engine = MockEngine.Default
        val origLocale = Locale.getDefault()

        try {
            Locale.setDefault(Locale.GERMANY)
            httpClientBuilder.build(engine).use { client ->
                client.get("https://example.com/")
            }
        } finally {
            Locale.setDefault(origLocale)
        }

        val request = engine.requestHistory.first()
        request.headers[HttpHeaders.UserAgent] shouldBe productIds.httpUserAgent
        request.headers[HttpHeaders.AcceptLanguage] shouldBe "de-DE, de;q=0.7, *;q=0.5"
    }

    @Test
    fun testContentNegotiation_DisabledByDefault() = runTest {
        val engine = MockEngine.Default

        httpClientBuilder.build(engine).use { client ->
            client.get("https://example.com/")
        }

        val request = engine.requestHistory.first()
        // without content negotiation, Ktor only sends its generic default Accept header
        request.headers[HttpHeaders.Accept] shouldBe "*/*"
    }

    @Test
    fun testContentNegotiation_EnabledWhenRequested() = runTest {
        val engine = MockEngine.Default

        httpClientBuilder.contentNegotiation(negotiateJson = true).build(engine).use { client ->
            client.get("https://example.com/")
        }

        val request = engine.requestHistory.first()
        request.headers[HttpHeaders.Accept].shouldNotBeNull() shouldContain "application/json"
    }

    @Test
    fun testContentEncoding_HandlesIdentityEncoding() = runTest {
        val engine = MockEngine.basic(
            "Some Content",
            headers = headersOf(HttpHeaders.ContentEncoding, "identity")
        )

        val response = httpClientBuilder.build(engine).use { client ->
            client.get("https://example.com/")
        }

        response.shouldBeOK()
        response.bodyAsText() shouldBe "Some Content"
    }

    @Test
    fun testFollowRedirects_DisabledByDefault() = runTest {
        val engine = MockEngine { request ->
            if (request.url.encodedPath == "/") {
                respond("", HttpStatusCode.Found, headersOf("Location", "https://example.com/redirected"))
            } else {
                respond("Target", HttpStatusCode.OK)
            }
        }

        val response = httpClientBuilder.build(engine).use { client ->
            client.get("https://example.com/")
        }

        // redirect is not followed, so we get the 302 response directly
        response shouldHaveStatus HttpStatusCode.Found
        engine.requestHistory shouldHaveSize 1
    }

    @Test
    fun testFollowRedirects_EnabledWhenRequested() = runTest {
        val engine = MockEngine { request ->
            if (request.url.encodedPath == "/") {
                respond("", HttpStatusCode.Found, headersOf("Location", "https://example.com/redirected"))
            } else {
                respond("Target", HttpStatusCode.OK)
            }
        }

        val response = httpClientBuilder.followRedirects(true).build(engine).use { client ->
            client.get("https://example.com/")
        }

        response.shouldBeOK()
        response.bodyAsText() shouldBe "Target"
        // initial request + followed redirect
        engine.requestHistory shouldHaveSize 2
    }

    @Test
    fun testLogging_RedactsSensitiveHeaders() = runTest {
        val secret = "Bearer super-secret-token-12345"
        val messages = mutableListOf<String>()
        val captureHandler = object : Handler() {
            override fun publish(record: LogRecord) {
                messages += record.message
            }
            override fun flush() {}
            override fun close() {}
        }
        val logger = Logger.getAnonymousLogger().apply {
            level = Level.FINEST
            useParentHandlers = false
            captureHandler.level = Level.FINEST
            addHandler(captureHandler)
        }
        val engine = MockEngine.basic(headers = headersOf(HttpHeaders.SetCookie, "session=secret-cookie-value"))

        httpClientBuilder
            .logTo(logger)
            .trafficLogLevel(LogLevel.ALL)
            .build(engine).use { client ->
                client.get("https://example.com/") {
                    header(HttpHeaders.Authorization, secret)
                }
            }

        val log = messages.joinToString("\n")
        // sensitive header values must be redacted
        log shouldContain "Authorization: ██\n"
        log shouldContain "Set-Cookie: ██\n"
    }


    /**
     * Appends a `Set-Cookie` header with the representation of [cookie].
     */
    fun HeadersBuilder.cookie(cookie: Cookie) {
        append(HttpHeaders.SetCookie, renderSetCookieHeader(cookie))
    }

}
