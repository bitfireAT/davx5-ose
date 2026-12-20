/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.webdav.operation

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Point
import android.os.CancellationSignal
import at.bitfire.davdroid.db.WebDavDocument
import at.bitfire.davdroid.webdav.cache.ThumbnailCache
import dagger.hilt.android.testing.BindValue
import dagger.hilt.android.testing.HiltAndroidTest
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test
import java.io.ByteArrayOutputStream
import javax.inject.Inject

@HiltAndroidTest
class OpenDocumentThumbnailOperationTest : WebDavOperationTest() {

    @Inject
    lateinit var operation: OpenDocumentThumbnailOperation

    @Inject
    lateinit var thumbnailCache: ThumbnailCache

    @BindValue
    @JvmField
    val httpClientBuilder = mockHttpClientBuilder()

    @Before
    fun clearThumbnailCache() {
        runBlocking {
            thumbnailCache.storage.clear()
        }
    }

    @Test
    fun testOpenDocumentThumbnail_returnsThumbnail() = runTest {
        val doc = insertDocumentWithMetadata()
        handler = { request ->
            when (request.method.value) {
                "GET" -> respond(
                    createTestImage(),
                    HttpStatusCode.OK,
                    headersOf(HttpHeaders.ContentType, "image/jpeg")
                )
                else -> respond("", HttpStatusCode.NotFound)
            }
        }

        val result = operation(doc.id.toString(), Point(96, 96), CancellationSignal())

        result.shouldNotBeNull()
    }

    @Test
    fun testOpenDocumentThumbnail_serverError_returnsNull() = runTest {
        val doc = insertDocumentWithMetadata()
        handler = { request ->
            when (request.method.value) {
                "GET" -> respond("", HttpStatusCode.InternalServerError)
                else -> respond("", HttpStatusCode.NotFound)
            }
        }

        val result = operation(doc.id.toString(), Point(96, 96), CancellationSignal())

        result.shouldBeNull()
    }


    // helpers

    private suspend fun insertDocumentWithMetadata(): WebDavDocument {
        val id = documentDao.insert(
            WebDavDocument(
                mountId = root.mountId,
                parentId = root.id,
                name = "image.jpg",
                isDirectory = false,
                size = 1,
                eTag = "test-etag-${System.nanoTime()}",
                lastModified = System.currentTimeMillis()
            )
        )
        return documentDao.get(id)!!
    }

    private fun createTestImage(): ByteArray {
        val bitmap = Bitmap.createBitmap(200, 200, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.BLUE)
        val baos = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, 100, baos)
        return baos.toByteArray()
    }

}
