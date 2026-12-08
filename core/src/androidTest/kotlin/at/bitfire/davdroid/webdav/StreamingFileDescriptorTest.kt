/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.webdav

import android.os.ParcelFileDescriptor
import androidx.test.ext.junit.runners.AndroidJUnit4
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isNull
import assertk.assertions.isTrue
import at.bitfire.dav4jvm.HttpUtils
import at.bitfire.davdroid.webdav.StreamingFileDescriptorTest.Companion.CONTENT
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
        val documentState: DocumentState?,
        val serverDate: Instant?,
        val success: Boolean
    )

    private val url = Url("https://mock.example.com/file.bin")


    @Test
    fun testUpload_sendsLastModifiedAndETag() = runTest {
        val callbackArgs = uploadAndAwait(
            HttpHeaders.LastModified to listOf(HttpUtils.formatDate(lastModified)),
            HttpHeaders.ETag to listOf("\"abc\"")
        )

        assertThat(callbackArgs.transferred).isEqualTo(CONTENT.length.toLong())
        assertThat(callbackArgs.documentState).isEqualTo(DocumentState("abc", lastModified))
        assertThat(callbackArgs.success).isTrue()
    }

    @Test
    fun testUpload_reportsDateHeader() = runTest {
        val callbackArgs = uploadAndAwait(
            HttpHeaders.Date to listOf(HttpUtils.formatDate(dateHeader))
        )

        assertThat(callbackArgs.documentState).isNull()
        assertThat(callbackArgs.serverDate).isEqualTo(dateHeader)
        assertThat(callbackArgs.success).isTrue()
    }

    @Test
    fun testUpload_unparseableLastModifiedIsIgnored() = runTest {
        val callbackArgs = uploadAndAwait(
            HttpHeaders.LastModified to listOf("not-a-date"),
            HttpHeaders.Date to listOf(HttpUtils.formatDate(dateHeader))
        )

        assertThat(callbackArgs.documentState).isNull()
        assertThat(callbackArgs.serverDate).isEqualTo(dateHeader)
        assertThat(callbackArgs.success).isTrue()
    }

    @Test
    fun testUpload_noMetadata_returnsNullDocumentState() = runTest {
        val callbackArgs = uploadAndAwait()

        assertThat(callbackArgs.documentState).isNull()
        assertThat(callbackArgs.serverDate).isNull()
        assertThat(callbackArgs.success).isTrue()
    }

    @Test
    fun testUpload_weakETagIsIgnored() = runTest {
        val callbackArgs = uploadAndAwait(
            HttpHeaders.LastModified to listOf(HttpUtils.formatDate(lastModified)),
            HttpHeaders.ETag to listOf("W/\"abc\"")
        )

        assertThat(callbackArgs.documentState).isEqualTo(DocumentState(null, lastModified))
    }

    @Test
    fun testUpload_httpError_reportsFailure() = runTest {
        val callbackArgs = uploadAndAwait(status = HttpStatusCode.InternalServerError)

        assertThat(callbackArgs.success).isFalse()
        assertThat(callbackArgs.documentState).isNull()
    }

    @Test
    fun testDownload_returnsNullDocumentState() = runTest {
        val result = CompletableDeferred<OnFinishedArgs>()
        val descriptor = streamingFileDescriptor(MockEngine { respond(CONTENT, HttpStatusCode.OK) }, result)

        val downloaded = downloadBytes(descriptor)
        val callbackArgs = result.await()

        assertThat(String(downloaded)).isEqualTo(CONTENT)
        assertThat(callbackArgs.transferred).isEqualTo(CONTENT.length.toLong())
        assertThat(callbackArgs.documentState).isNull()
        assertThat(callbackArgs.serverDate).isNull()
        assertThat(callbackArgs.success).isTrue()
    }

    @Test
    fun testDownload_returnedFdNotClosedAfterTransfer() = runTest {
        val result = CompletableDeferred<OnFinishedArgs>()
        val descriptor = streamingFileDescriptor(MockEngine { respond(CONTENT, HttpStatusCode.OK) }, result)
        val fd = descriptor.download()
        result.await()

        val downloaded = ParcelFileDescriptor.AutoCloseInputStream(fd).use { it.readBytes() }

        assertThat(String(downloaded)).isEqualTo(CONTENT)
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
        finishedCallback = { transferred, documentState, serverDate, success ->
            result.complete(OnFinishedArgs(transferred, documentState, serverDate, success))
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
