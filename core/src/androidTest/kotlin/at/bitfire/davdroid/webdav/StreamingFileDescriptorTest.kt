/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.webdav

import android.os.ParcelFileDescriptor
import androidx.test.ext.junit.runners.AndroidJUnit4
import at.bitfire.dav4jvm.HttpUtils
import at.bitfire.davdroid.webdav.StreamingFileDescriptor.UploadResult
import at.bitfire.davdroid.webdav.StreamingFileDescriptorTest.Companion.CONTENT
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.Url
import io.ktor.http.headersOf
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import java.io.FileOutputStream
import java.time.Instant
import java.util.logging.Logger

@RunWith(AndroidJUnit4::class)
class StreamingFileDescriptorTest {

    companion object {
        private val lastModified = Instant.parse("2025-12-08T10:00:00Z")
        private val dateHeader = Instant.parse("2025-12-08T11:00:00Z")
        private const val CONTENT = "streaming file descriptor test data"
    }

    data class OnFinishedArgs(
        val transferred: Long,
        val uploadResult: UploadResult?,
        val success: Boolean
    )

    private val url = Url("https://mock.example.com/file.bin")


    @Test
    fun testUpload_sendsLastModifiedAndETag() = runTest {
        val callbackArgs = uploadAndAwait(
            HttpHeaders.LastModified to listOf(HttpUtils.formatDate(lastModified)),
            HttpHeaders.ETag to listOf("\"abc\"")
        )

        callbackArgs shouldBe OnFinishedArgs(
            transferred = CONTENT.length.toLong(),
            uploadResult = UploadResult(DocumentState("abc", lastModified), null),
            success = true
        )
    }

    @Test
    fun testUpload_reportsDateHeader() = runTest {
        val callbackArgs = uploadAndAwait(
            HttpHeaders.Date to listOf(HttpUtils.formatDate(dateHeader))
        )

        callbackArgs shouldBe OnFinishedArgs(
            transferred = CONTENT.length.toLong(),
            uploadResult = UploadResult(null, dateHeader),
            success = true
        )
    }

    @Test
    fun testUpload_unparseableLastModifiedIsIgnored() = runTest {
        val callbackArgs = uploadAndAwait(
            HttpHeaders.LastModified to listOf("not-a-date"),
            HttpHeaders.Date to listOf(HttpUtils.formatDate(dateHeader))
        )

        callbackArgs shouldBe OnFinishedArgs(
            transferred = CONTENT.length.toLong(),
            uploadResult = UploadResult(null, dateHeader),
            success = true
        )
    }

    @Test
    fun testUpload_noMetadata_returnsNullDocumentState() = runTest {
        val callbackArgs = uploadAndAwait()

        callbackArgs shouldBe OnFinishedArgs(
            transferred = CONTENT.length.toLong(),
            uploadResult = UploadResult(null, null),
            success = true
        )
    }

    @Test
    fun testUpload_weakETagIsIgnored() = runTest {
        val callbackArgs = uploadAndAwait(
            HttpHeaders.LastModified to listOf(HttpUtils.formatDate(lastModified)),
            HttpHeaders.ETag to listOf("W/\"abc\"")
        )

        callbackArgs.uploadResult shouldBe UploadResult(DocumentState(null, lastModified), null)
    }

    @Test
    fun testUpload_httpError_reportsFailure() = runTest {
        val callbackArgs = uploadAndAwait(status = HttpStatusCode.InternalServerError)

        callbackArgs.success shouldBe false
        callbackArgs.uploadResult.shouldBeNull()
    }

    @Test
    fun testDownload_returnsNoUploadResult() = runTest {
        val result = CompletableDeferred<OnFinishedArgs>()
        val descriptor = streamingFileDescriptor(MockEngine { respond(CONTENT, HttpStatusCode.OK) }, result)

        val downloaded = downloadBytes(descriptor)
        val callbackArgs = result.await()

        String(downloaded) shouldBe CONTENT
        callbackArgs shouldBe OnFinishedArgs(transferred = CONTENT.length.toLong(), uploadResult = null, success = true)
    }

    @Test
    fun testDownload_returnedFdNotClosedAfterTransfer() = runTest {
        val result = CompletableDeferred<OnFinishedArgs>()
        val descriptor = streamingFileDescriptor(MockEngine { respond(CONTENT, HttpStatusCode.OK) }, result)
        val fd = descriptor.download()
        result.await()

        val downloaded = ParcelFileDescriptor.AutoCloseInputStream(fd).use { it.readBytes() }

        String(downloaded) shouldBe CONTENT
    }


    // helpers

    private fun TestScope.streamingFileDescriptor(
        engine: MockEngine,
        result: CompletableDeferred<OnFinishedArgs>
    ) = StreamingFileDescriptor(
        client = HttpClient(engine = engine),
        url = url,
        mimeType = null,
        // cancelled at the end of the test, but runs on real threads
        externalScope = CoroutineScope(backgroundScope.coroutineContext + Dispatchers.IO),
        finishedCallback = { transferred, uploadResult, success ->
            result.complete(OnFinishedArgs(transferred, uploadResult, success))
        },
        logger = Logger.getLogger(StreamingFileDescriptorTest::class.java.name)
    )

    private fun downloadBytes(descriptor: StreamingFileDescriptor): ByteArray {
        val fd = descriptor.download()
        return ParcelFileDescriptor.AutoCloseInputStream(fd).use { it.readBytes() }
    }

    /** Uploads [CONTENT] to a server that responds with [status] and [headers]. */
    private suspend fun TestScope.uploadAndAwait(
        vararg headers: Pair<String, List<String>>,
        status: HttpStatusCode = HttpStatusCode.Created
    ): OnFinishedArgs {
        val result = CompletableDeferred<OnFinishedArgs>()
        val engine = MockEngine { request ->
            request.body.toByteArray()
            respond("", status, headersOf(*headers))
        }
        val descriptor = streamingFileDescriptor(engine, result)
        descriptor.upload().use { fd ->
            FileOutputStream(fd.fileDescriptor).use { it.write(CONTENT.toByteArray()) }
        }
        return result.await()
    }

}
