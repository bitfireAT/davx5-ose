/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.webdav.thumbnail

import android.graphics.Point
import at.bitfire.davdroid.TestUtils.eventuallyRealTime
import at.bitfire.davdroid.db.WebDavDocument
import at.bitfire.davdroid.webdav.DavHttpClientBuilder
import at.bitfire.davdroid.webdav.RandomAccessCallbackWrapper
import at.bitfire.davdroid.webdav.operation.WebDavOperationTest
import dagger.hilt.android.testing.BindValue
import dagger.hilt.android.testing.HiltAndroidTest
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.ints.shouldBeGreaterThan
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.utils.io.writeFully
import io.ktor.utils.io.writer
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.isActive
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeout
import org.junit.Test
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger
import java.util.logging.Logger
import javax.inject.Inject
import kotlin.time.Duration.Companion.seconds

@HiltAndroidTest
class VideoThumbnailProviderTest : WebDavOperationTest() {

    @Inject
    lateinit var logger: Logger

    @Inject
    lateinit var provider: VideoThumbnailProvider

    @Inject
    lateinit var randomAccessCallbackWrapperFactory: RandomAccessCallbackWrapper.Factory

    private val clients = CopyOnWriteArrayList<HttpClient>()

    @BindValue
    @JvmField
    val httpClientBuilder: DavHttpClientBuilder = mockk {
        coEvery { build(any(), any()) } answers { HttpClient(mockEngine).also { clients += it } }
    }

    private val sizeHint = Point(96, 96)

    /** Not a playable video. */
    private val dummyVideo = ByteArray(200_000)


    @Test
    fun getThumbnail_returnsNull_whenRangesNotAdvertised() = runTest {
        serve(dummyVideo, acceptRanges = null)
        val doc = insertVideo()

        val thumbnail = provider.getThumbnail(doc, sizeHint)

        thumbnail.shouldBeNull()
        getRequests().shouldBeEmpty()
    }

    @Test
    fun getThumbnail_doesNotDownloadWholeVideo_whenServerIgnoresRange() = runTest {
        val completeDownloads = AtomicInteger()
        serve(dummyVideo) {
            // real dispatcher because the retriever blocks the test scheduler
            val body = CoroutineScope(Dispatchers.IO).writer {
                channel.writeFully(ByteArray(10 * 1024 * 1024))
                completeDownloads.incrementAndGet()
            }
            respond(body.channel, HttpStatusCode.OK)
        }
        val doc = insertVideo()

        val thumbnail = provider.getThumbnail(doc, sizeHint)

        thumbnail.shouldBeNull()
        getRequests().size shouldBeGreaterThan 0
        completeDownloads.get() shouldBe 0
    }

    @Test
    fun getThumbnail_returnsNull_whenVideoIsDamaged() = runTest {
        serve(dummyVideo)
        val doc = insertVideo()

        val thumbnail = provider.getThumbnail(doc, sizeHint)

        thumbnail.shouldBeNull()
        getRequests().size shouldBeGreaterThan 0
    }

    @Test
    fun getThumbnail_returnsNull_andClosesClient_whenHeadFails() = runTest {
        handler = { respond("", HttpStatusCode.NotFound) }
        val doc = insertVideo()

        val thumbnail = provider.getThumbnail(doc, sizeHint)

        thumbnail.shouldBeNull()
        clients.map { it.isActive } shouldBe listOf(false)
    }

    @Test
    fun getThumbnail_closesClient() = runTest {
        serve(dummyVideo)
        val doc = insertVideo()

        provider.getThumbnail(doc, sizeHint)

        getRequests().size shouldBeGreaterThan 0
        eventuallyRealTime { clients.map { it.isActive } shouldBe listOf(false) }
    }

    /** Uses real dispatchers and a separate scope so that a blocked retriever can't block the test. */
    @Test
    fun getThumbnail_endsPromptly_whenCancelled() = runBlocking<Unit> {
        val downloadStarted = CompletableDeferred<Unit>()
        serve(dummyVideo) {
            downloadStarted.complete(Unit)
            awaitCancellation()
        }
        val doc = insertVideo()
        val realTimeProvider = VideoThumbnailProvider(
            davClientBuilder = httpClientBuilder,
            db = db,
            ioDispatcher = Dispatchers.IO,
            logger = logger,
            randomAccessCallbackWrapperFactory = randomAccessCallbackWrapperFactory
        )

        val job = CoroutineScope(Dispatchers.IO).async { realTimeProvider.getThumbnail(doc, sizeHint) }
        withTimeout(10.seconds) { downloadStarted.await() }
        withTimeout(5.seconds) { job.cancelAndJoin() }

        job.isCancelled shouldBe true
        eventuallyRealTime { clients.map { it.isActive } shouldBe listOf(false) }
    }


    // helpers

    private suspend fun insertVideo(): WebDavDocument =
        insertDocumentWithMetadata(name = "video.mp4", mimeType = ContentType.Video.MP4)

    private fun getRequests(): List<HttpRequestData> =
        mockEngine.requestHistory.filter { it.method == HttpMethod.Get }

    /** Lets the mock server offer [video]; GET requests are answered by [onGet]. */
    private fun serve(
        video: ByteArray,
        acceptRanges: String? = "bytes",
        onGet: suspend MockRequestHandleScope.(HttpRequestData) -> HttpResponseData = { respondRange(video, it) }
    ) {
        val headers = listOfNotNull(
            HttpHeaders.ContentLength to listOf(video.size.toString()),
            HttpHeaders.ETag to listOf("\"etag\""),
            acceptRanges?.let { HttpHeaders.AcceptRanges to listOf(it) }
        )
        handler = { request ->
            when (request.method) {
                HttpMethod.Head -> respond("", HttpStatusCode.OK, headersOf(*headers.toTypedArray()))
                HttpMethod.Get -> onGet(request)
                else -> respond("", HttpStatusCode.MethodNotAllowed)
            }
        }
    }

    private fun MockRequestHandleScope.respondRange(video: ByteArray, request: HttpRequestData): HttpResponseData =
        respond(video.sliceArray(requestedRange(request)), HttpStatusCode.PartialContent)

    private fun requestedRange(request: HttpRequestData): IntRange {
        val (first, last) = request.headers[HttpHeaders.Range].shouldNotBeNull()
            .removePrefix("bytes=").split('-').map { it.toInt() }
        return first..last
    }

}
