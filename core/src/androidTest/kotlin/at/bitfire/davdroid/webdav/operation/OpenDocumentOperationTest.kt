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
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.Test
import java.io.FileOutputStream
import java.time.Instant
import javax.inject.Inject
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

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
        respondToPut(
            HttpHeaders.LastModified to listOf(HttpUtils.formatDate(serverLastModified)),
            HttpHeaders.ETag to listOf("\"new-etag\"")
        )

        openAndWrite(doc.id)
        val updated = awaitMetadataUpdate(doc.id)

        assertThat(updated.size).isEqualTo(CONTENT.length.toLong())
        assertThat(updated.lastModified).isEqualTo(serverLastModified.toEpochMilli())
        assertThat(updated.eTag).isEqualTo("new-etag")
    }

    @Test
    fun testOpenDocument_write_fallsBackToDateHeader() = runTest {
        val doc = insertDocumentWithMetadata()
        respondToPut(HttpHeaders.Date to listOf(HttpUtils.formatDate(serverDate)))

        openAndWrite(doc.id)
        val updated = awaitMetadataUpdate(doc.id)

        assertThat(updated.lastModified).isEqualTo(serverDate.toEpochMilli())
        assertThat(updated.eTag).isNull()
    }

    @Test
    fun testOpenDocument_write_noMetadata_fallsBackToLocalTimeAndClearsETag() = runTest {
        val doc = insertDocumentWithMetadata()
        val start = System.currentTimeMillis()
        respondToPut()

        openAndWrite(doc.id)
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
        val downloaded = ParcelFileDescriptor.AutoCloseInputStream(fd).use { it.readBytes() }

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
        // StreamingFileDescriptor closes the descriptor when the transfer has finished
        awaitUntil { !fd.fileDescriptor.valid() }

        assertThat(documentDao.get(doc.id)!!).isEqualTo(doc)
    }


    // helpers

    private suspend fun insertDocumentWithMetadata(): WebDavDocument {
        val id = documentDao.insert(
            WebDavDocument(
                mountId = root.mountId,
                parentId = root.id,
                name = "file.bin",
                isDirectory = false,
                size = 1,
                eTag = OLD_ETAG,
                lastModified = OLD_LAST_MODIFIED
            )
        )
        return documentDao.get(id)!!
    }

    /** Lets the mock server accept HEAD and PUT requests; PUT responses carry [headers]. */
    private fun respondToPut(vararg headers: Pair<String, List<String>>) {
        handler = { request ->
            when (request.method.value) {
                "HEAD" -> respond("", HttpStatusCode.OK)
                "PUT" -> {
                    request.body.toByteArray()
                    respond("", HttpStatusCode.Created, headersOf(*headers))
                }
                else -> respond("", HttpStatusCode.NotFound)
            }
        }
    }

    private suspend fun openAndWrite(id: Long) {
        operation(id.toString(), "w", null).use { fd ->
            FileOutputStream(fd.fileDescriptor).use { it.write(CONTENT.toByteArray()) }
        }
    }

    private suspend fun awaitMetadataUpdate(id: Long): WebDavDocument {
        awaitUntil { documentDao.get(id)!!.lastModified != OLD_LAST_MODIFIED }
        return documentDao.get(id)!!
    }

    /** Polls [condition] in real time (not the virtual time of runTest). */
    private suspend fun awaitUntil(condition: suspend () -> Boolean) {
        withContext(Dispatchers.IO) {
            withTimeoutOrNull(5.seconds) {
                while (!condition())
                    delay(50.milliseconds)
            }
        } ?: fail("Condition not met within 5 s")
    }

}
