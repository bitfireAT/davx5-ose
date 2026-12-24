/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.webdav.thumbnail

import android.graphics.Point
import at.bitfire.davdroid.TestUtils.eventuallyRealTime
import at.bitfire.davdroid.webdav.DavHttpClientBuilder
import at.bitfire.davdroid.webdav.RandomAccessCallbackWrapper
import at.bitfire.davdroid.webdav.operation.WebDavOperationTest
import dagger.hilt.android.testing.BindValue
import dagger.hilt.android.testing.HiltAndroidTest
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldNotBeEmpty
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.utils.io.ByteChannel
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.Test
import java.util.logging.Logger
import javax.inject.Inject

@HiltAndroidTest
class SimpleVideoThumbnailProviderTest : WebDavOperationTest() {

    @Inject
    lateinit var logger: Logger

    @Inject
    lateinit var provider: SimpleVideoThumbnailProvider

    @Inject
    lateinit var randomAccessCallbackWrapperFactory: RandomAccessCallbackWrapper.Factory

    private val httpClient = HttpClient(mockEngine)

    @BindValue
    @JvmField
    val httpClientBuilder: DavHttpClientBuilder = mockk {
        coEvery { build(any(), any()) } returns httpClient
    }

    private val sizeHint = Point(96, 96)


    @Test
    fun getThumbnail_returnsNull_whenRangesNotAdvertised() = runTest {
        serveDamagedVideo(acceptRanges = "none")
        val doc = insertDocumentWithMetadata(name = "video.mp4")

        val thumbnail = provider.getThumbnail(doc, sizeHint)

        thumbnail.shouldBeNull()
        getRequests().shouldBeEmpty()
    }

    @Test(timeout = 10_000)
    fun getThumbnail_doesNotDownloadWholeVideo_whenServerIgnoresRange() = runTest {
        serveDamagedVideo {
            val endlessBody = ByteChannel()
            respond(endlessBody, HttpStatusCode.OK)
        }
        val doc = insertDocumentWithMetadata(name = "video.mp4")

        val thumbnail = provider.getThumbnail(doc, sizeHint)

        thumbnail.shouldBeNull()
        getRequests().shouldNotBeEmpty()
    }

    @Test
    fun getThumbnail_returnsNull_whenVideoIsDamaged() = runTest {
        serveDamagedVideo()
        val doc = insertDocumentWithMetadata(name = "video.mp4")

        val thumbnail = provider.getThumbnail(doc, sizeHint)

        thumbnail.shouldBeNull()
        getRequests().shouldNotBeEmpty()
    }

    @Test
    fun getThumbnail_returnsNull_andClosesClient_whenHeadFails() = runTest {
        handler = { respond("", HttpStatusCode.NotFound) }
        val doc = insertDocumentWithMetadata(name = "video.mp4")

        val thumbnail = provider.getThumbnail(doc, sizeHint)

        thumbnail.shouldBeNull()
        httpClient.isActive shouldBe false
    }

    @Test
    fun getThumbnail_closesClient() = runTest {
        serveDamagedVideo()
        val doc = insertDocumentWithMetadata(name = "video.mp4")

        provider.getThumbnail(doc, sizeHint)

        eventuallyRealTime { httpClient.isActive shouldBe false }
    }

    /** Uses real dispatchers because the retriever blocks its thread. */
    @Test(timeout = 10_000)
    fun getThumbnail_endsPromptly_whenCancelled() = runBlocking<Unit> {
        val downloadStarted = CompletableDeferred<Unit>()
        serveDamagedVideo {
            downloadStarted.complete(Unit)
            awaitCancellation()
        }
        val doc = insertDocumentWithMetadata(name = "video.mp4")
        val provider = SimpleVideoThumbnailProvider(
            httpClientBuilder, db, Dispatchers.IO, logger, randomAccessCallbackWrapperFactory
        )

        val job = launch { provider.getThumbnail(doc, sizeHint) }
        downloadStarted.await()
        job.cancelAndJoin()

        eventuallyRealTime { httpClient.isActive shouldBe false }
    }


    // helpers

    private fun getRequests(): List<HttpRequestData> =
        mockEngine.requestHistory.filter { it.method == HttpMethod.Get }

    /** Serves a file that is no valid video and fits into a single page. GET requests are answered by [onGet]. */
    private fun serveDamagedVideo(
        acceptRanges: String = "bytes",
        onGet: suspend MockRequestHandleScope.() -> HttpResponseData = {
            respond(ByteArray(1000), HttpStatusCode.PartialContent)
        }
    ) {
        handler = { request ->
            if (request.method == HttpMethod.Head)
                respond(
                    "", headers = headersOf(
                        HttpHeaders.AcceptRanges to listOf(acceptRanges),
                        HttpHeaders.ContentLength to listOf("1000"),
                        HttpHeaders.ETag to listOf("\"etag\"")
                    )
                )
            else
                onGet()
        }
    }

}
