/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.webdav

import android.os.ParcelFileDescriptor
import androidx.test.ext.junit.runners.AndroidJUnit4
import at.bitfire.dav4jvm.HttpUtils
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isNull
import assertk.assertions.isTrue
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.Url
import io.ktor.http.headersOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayOutputStream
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
        val serverState: DocumentState?,
        val success: Boolean
    )

    private val url = Url("https://mock.example.com/file.bin")


    private fun streamingFileDescriptor(
        engine: MockEngine,
        callback: suspend (OnFinishedArgs) -> Unit
    ): StreamingFileDescriptor {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        return StreamingFileDescriptor(
            HttpClient(engine), url, null, scope,
            object: StreamingFileDescriptor.OnSuccessCallback {
                override suspend fun onFinished(transferred: Long, serverState: DocumentState?, success: Boolean) =
                    callback(OnFinishedArgs(transferred, serverState, success))
            },
            Logger.getLogger(StreamingFileDescriptorTest::class.java.name)
        )
    }

    private fun downloadBytes(descriptor: StreamingFileDescriptor): ByteArray {
        val fd = descriptor.download()
        return ParcelFileDescriptor.AutoCloseInputStream(fd).use { input ->
            val buf = ByteArrayOutputStream()
            input.copyTo(buf)
            buf.toByteArray()
        }
    }

    private suspend fun awaitResult(results: Channel<OnFinishedArgs>): OnFinishedArgs =
        results.receive()


    @Test
    fun testUpload_sendsLastModifiedAndETag() = runTest {
        val results = Channel<OnFinishedArgs>(Channel.UNLIMITED)
        val engine = MockEngine {
            respond("", HttpStatusCode.Created, headersOf(
                HttpHeaders.LastModified to listOf(HttpUtils.formatDate(lastModified)),
                HttpHeaders.ETag to listOf("\"abc\"")
            ))
        }

        val args = uploadAndAwait(engine, CONTENT.toByteArray(), results)

        assertThat(args.serverState).isEqualTo(DocumentState("abc", lastModified))
        assertThat(args.success).isTrue()
    }

    @Test
    fun testUpload_fallsBackToDateHeader() = runTest {
        val results = Channel<OnFinishedArgs>(Channel.UNLIMITED)
        val engine = MockEngine {
            respond("", HttpStatusCode.Created, headersOf(
                HttpHeaders.Date to listOf(HttpUtils.formatDate(dateHeader))
            ))
        }

        val args = uploadAndAwait(engine, CONTENT.toByteArray(), results)

        assertThat(args.serverState).isEqualTo(DocumentState(null, dateHeader))
        assertThat(args.success).isTrue()
    }

    @Test
    fun testUpload_unparseableLastModified_fallsBackToDateHeader() = runTest {
        val results = Channel<OnFinishedArgs>(Channel.UNLIMITED)
        val engine = MockEngine {
            respond("", HttpStatusCode.Created, headersOf(
                HttpHeaders.LastModified to listOf("not-a-date"),
                HttpHeaders.Date to listOf(HttpUtils.formatDate(dateHeader))
            ))
        }

        val args = uploadAndAwait(engine, CONTENT.toByteArray(), results)

        assertThat(args.serverState).isEqualTo(DocumentState(null, dateHeader))
        assertThat(args.success).isTrue()
    }

    @Test
    fun testUpload_noMetadata_returnsNullServerState() = runTest {
        val results = Channel<OnFinishedArgs>(Channel.UNLIMITED)
        val engine = MockEngine {
            respond("", HttpStatusCode.Created)
        }

        val args = uploadAndAwait(engine, CONTENT.toByteArray(), results)

        assertThat(args.serverState).isNull()
        assertThat(args.success).isTrue()
    }

    @Test
    fun testUpload_weakETagIsIgnored() = runTest {
        val results = Channel<OnFinishedArgs>(Channel.UNLIMITED)
        val engine = MockEngine {
            respond("", HttpStatusCode.Created, headersOf(
                HttpHeaders.LastModified to listOf(HttpUtils.formatDate(lastModified)),
                HttpHeaders.ETag to listOf("W/\"abc\"")
            ))
        }

        val args = uploadAndAwait(engine, CONTENT.toByteArray(), results)

        assertThat(args.serverState).isEqualTo(DocumentState(null, lastModified))
    }

    @Test
    fun testUpload_httpError_reportsFailure() = runTest {
        val results = Channel<OnFinishedArgs>(Channel.UNLIMITED)
        val engine = MockEngine {
            respond("", HttpStatusCode.InternalServerError)
        }

        val args = uploadAndAwait(engine, CONTENT.toByteArray(), results)

        assertThat(args.success).isFalse()
        assertThat(args.serverState).isNull()
    }

    @Test
    fun testDownload_returnsNullServerState() = runTest {
        val results = Channel<OnFinishedArgs>(Channel.UNLIMITED)
        val engine = MockEngine {
            respond(CONTENT, HttpStatusCode.OK)
        }
        val descriptor = streamingFileDescriptor(engine) { results.send(it) }

        val downloaded = downloadBytes(descriptor)
        val args = awaitResult(results)

        assertThat(String(downloaded)).isEqualTo(CONTENT)
        assertThat(args.serverState).isNull()
        assertThat(args.success).isTrue()
    }


    private suspend fun uploadAndAwait(
        engine: MockEngine,
        bytes: ByteArray,
        results: Channel<OnFinishedArgs>
    ): OnFinishedArgs {
        val descriptor = streamingFileDescriptor(engine) { results.send(it) }
        val fd = descriptor.upload()
        FileOutputStream(fd.fileDescriptor).use { it.write(bytes) }
        fd.close()
        return awaitResult(results)
    }

}
