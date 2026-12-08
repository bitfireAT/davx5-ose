/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.webdav.operation

import android.os.ParcelFileDescriptor
import assertk.assertThat
import assertk.assertions.isBetween
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
import assertk.fail
import at.bitfire.dav4jvm.HttpUtils
import at.bitfire.davdroid.db.WebDavDocument
import dagger.hilt.android.testing.BindValue
import dagger.hilt.android.testing.HiltAndroidTest
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.FileOutputStream
import java.time.Instant
import javax.inject.Inject
import kotlin.time.Duration.Companion.milliseconds

@HiltAndroidTest
class OpenDocumentOperationTest : WebDavOperationTest() {

    @Inject
    lateinit var operation: OpenDocumentOperation

    @BindValue
    @JvmField
    val httpClientBuilder = mockHttpClientBuilder()

    companion object {
        private val serverLastModified = Instant.parse("2025-12-08T10:00:00Z")
        private val serverDate = Instant.parse("2025-12-08T11:00:00Z")
        private const val OLD_LAST_MODIFIED = 1000000L
        private const val OLD_ETAG = "old-etag"
        private const val CONTENT = "open document test data"
    }


    @Test
    fun testOpenDocument_write_storesServerMetadata() = runTest {
        val doc = insertDocumentWithMetadata()
        handler = { request ->
            when (request.method.value) {
                "HEAD" -> respond("", HttpStatusCode.OK)
                "PUT" -> {
                    request.body.toByteArray()
                    respond("", HttpStatusCode.Created, headersOf(
                        HttpHeaders.LastModified to listOf(HttpUtils.formatDate(serverLastModified)),
                        HttpHeaders.ETag to listOf("\"new-etag\"")
                    ))
                }
                else -> respond("", HttpStatusCode.NotFound)
            }
        }

        openAndWrite("w")
        val updated = awaitMetadataUpdate(doc.id)

        assertThat(updated.size).isEqualTo(CONTENT.length.toLong())
        assertThat(updated.lastModified).isEqualTo(serverLastModified.toEpochMilli())
        assertThat(updated.eTag).isEqualTo("new-etag")
    }

    @Test
    fun testOpenDocument_write_fallsBackToDateHeader() = runTest {
        val doc = insertDocumentWithMetadata()
        handler = { request ->
            when (request.method.value) {
                "HEAD" -> respond("", HttpStatusCode.OK)
                "PUT" -> {
                    request.body.toByteArray()
                    respond("", HttpStatusCode.Created, headersOf(
                        HttpHeaders.Date to listOf(HttpUtils.formatDate(serverDate))
                    ))
                }
                else -> respond("", HttpStatusCode.NotFound)
            }
        }

        openAndWrite("w")
        val updated = awaitMetadataUpdate(doc.id)

        assertThat(updated.lastModified).isEqualTo(serverDate.toEpochMilli())
        assertThat(updated.eTag).isNull()
    }

    @Test
    fun testOpenDocument_write_noMetadata_fallsBackToLocalTimeAndClearsETag() = runTest {
        val doc = insertDocumentWithMetadata()
        val start = System.currentTimeMillis()
        handler = { request ->
            when (request.method.value) {
                "HEAD" -> respond("", HttpStatusCode.OK)
                "PUT" -> {
                    request.body.toByteArray()
                    respond("", HttpStatusCode.Created)
                }
                else -> respond("", HttpStatusCode.NotFound)
            }
        }

        openAndWrite("w")
        val updated = awaitMetadataUpdate(doc.id)
        val end = System.currentTimeMillis()

        assertThat(updated.size).isEqualTo(CONTENT.length.toLong())
        assertThat(updated.lastModified!!).isBetween(start - 1000, end + 1000)
        assertThat(updated.eTag).isNull()
    }

    @Test
    fun testOpenDocument_read_doesNotUpdateDocument() = runTest {
        val doc = insertDocumentWithMetadata()
        handler = { request ->
            when (request.method.value) {
                "HEAD" -> respond("", HttpStatusCode.OK)
                "GET" -> respond(CONTENT, HttpStatusCode.OK)
                else -> respond("", HttpStatusCode.NotFound)
            }
        }

        val fd = operation(doc.id.toString(), "r", null)
        val downloaded = ParcelFileDescriptor.AutoCloseInputStream(fd).use { input ->
            val buf = ByteArrayOutputStream()
            input.copyTo(buf)
            buf.toByteArray()
        }

        assertThat(String(downloaded)).isEqualTo(CONTENT)
        assertThat(documentDao.get(doc.id)!!).isEqualTo(doc)
    }

    @Test
    fun testOpenDocument_failedUpload_doesNotUpdateDocument() = runTest {
        val doc = insertDocumentWithMetadata()
        handler = { request ->
            when (request.method.value) {
                "HEAD" -> respond("", HttpStatusCode.OK)
                "PUT" -> respond("", HttpStatusCode.InternalServerError)
                else -> respond("", HttpStatusCode.NotFound)
            }
        }

        val fd = operation(doc.id.toString(), "w", null)
        awaitFdClosed(fd)

        assertThat(documentDao.get(doc.id)!!).isEqualTo(doc)
    }


    // helpers

    private suspend fun insertDocumentWithMetadata(): WebDavDocument {
        val doc = insertDocument(root, "file.bin", isDirectory = false)
        documentDao.update(doc.copy(lastModified = OLD_LAST_MODIFIED, eTag = OLD_ETAG, size = 1))
        return documentDao.get(doc.id)!!
    }

    private suspend fun openAndWrite(mode: String) {
        val doc = documentDao.getByParentAndName(root.mountId, root.id, "file.bin")!!
        operation(doc.id.toString(), mode, null).use { fd ->
            FileOutputStream(fd.fileDescriptor).use { it.write(CONTENT.toByteArray()) }
        }
    }

    private suspend fun awaitMetadataUpdate(id: Long): WebDavDocument {
        val end = System.nanoTime() + 5_000_000_000L
        while (System.nanoTime() < end) {
            documentDao.get(id)?.let { doc ->
                if (doc.lastModified != OLD_LAST_MODIFIED)
                    return doc
            }
            withContext(Dispatchers.IO) { delay(50.milliseconds) }
        }
        fail("Document metadata was not updated within 5 s")
    }

    /** Polls until the transfer has finished; StreamingFileDescriptor closes the descriptor in its finally block. */
    private suspend fun awaitFdClosed(fd: ParcelFileDescriptor) {
        val end = System.nanoTime() + 5_000_000_000L
        while (fd.fileDescriptor.valid()) {
            if (System.nanoTime() > end)
                fail("Descriptor was not closed within 5 s")
            withContext(Dispatchers.IO) { delay(50.milliseconds) }
        }
    }

}
