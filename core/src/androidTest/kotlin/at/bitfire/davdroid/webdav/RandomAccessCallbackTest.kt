/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.webdav

import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.Url
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import javax.inject.Inject

@HiltAndroidTest
class RandomAccessCallbackTest {

    @get:Rule
    val hiltRule = HiltAndroidRule(this)

    @Inject
    lateinit var callbackFactory: RandomAccessCallback.Factory

    private val content = ByteArray(2500) { it.toByte() }

    private val mockEngine = MockEngine { request ->
        val (first, last) = request.headers[HttpHeaders.Range]!!
            .removePrefix("bytes=").split('-').map { it.toInt() }
        respond(content.copyOfRange(first, last + 1), HttpStatusCode.PartialContent)
    }

    private val scope = CoroutineScope(SupervisorJob())
    private lateinit var callback: RandomAccessCallback

    @Before
    fun setUp() {
        hiltRule.inject()
    }

    @After
    fun tearDown() {
        callback.onRelease()
        scope.cancel()
    }


    @Test
    fun onRead_requestsPagesOfGivenSize() {
        val buffer = ByteArray(content.size)
        callback = callbackFactory.create(
            httpClient = HttpClient(mockEngine),
            url = Url("https://mock.example.com/file"),
            mimeType = null,
            headResponse = HeadResponse(size = content.size.toLong(), eTag = "etag", supportsPartial = true),
            pageSize = 1000,
            externalScope = scope
        )

        val bytesRead = callback.onRead(0, content.size, buffer)

        bytesRead shouldBe content.size
        buffer shouldBe content
        mockEngine.requestHistory.map { it.headers[HttpHeaders.Range] } shouldContainExactly
            listOf("bytes=0-999", "bytes=1000-1999", "bytes=2000-2499")
    }

}
