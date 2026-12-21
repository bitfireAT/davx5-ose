/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.webdav.thumbnail

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Point
import android.net.ConnectivityManager
import androidx.test.platform.app.InstrumentationRegistry
import at.bitfire.davdroid.db.WebDavDocument
import at.bitfire.davdroid.di.ConnectivityManagerModule
import at.bitfire.davdroid.webdav.operation.WebDavOperationTest
import dagger.hilt.android.testing.BindValue
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.UninstallModules
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.ktor.client.engine.mock.respond
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Test
import java.io.ByteArrayOutputStream
import javax.inject.Inject

@HiltAndroidTest
@UninstallModules(ConnectivityManagerModule::class)
class DownloadThumbnailProviderTest : WebDavOperationTest() {

    @Inject
    lateinit var provider: DownloadThumbnailProvider

    @BindValue
    @JvmField
    val connectivityManager: ConnectivityManager = mockk {
        every { restrictBackgroundStatus } returns ConnectivityManager.RESTRICT_BACKGROUND_STATUS_DISABLED
    }

    @BindValue
    @JvmField
    val httpClientBuilder = mockHttpClientBuilder()

    @Test
    fun getThumbnail_returnsNull_whenDataSaverEnabled() = runTest {
        every { connectivityManager.restrictBackgroundStatus } returns ConnectivityManager.RESTRICT_BACKGROUND_STATUS_ENABLED
        val doc = insertDocumentWithMetadata(size = 1, mimeType = ContentType.Image.JPEG)
        handler = { request ->
            when (request.method.value) {
                "GET" -> respond(createTestJpeg(200, 200), HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "image/jpeg"))
                else -> respond("", HttpStatusCode.NotFound)
            }
        }

        val result = provider.getThumbnail(doc, Point(96, 96))

        result.shouldBeNull()
        mockEngine.requestHistory.shouldBeEmpty()
    }

    @Test
    fun getThumbnail_returnsNull_forNonImageMimeType() = runTest {
        val doc = insertDocumentWithMetadata(size = 1, mimeType = ContentType.Video.MP4)
        handler = { request ->
            when (request.method.value) {
                "GET" -> respond(createTestJpeg(200, 200), HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "image/jpeg"))
                else -> respond("", HttpStatusCode.NotFound)
            }
        }

        val result = provider.getThumbnail(doc, Point(96, 96))

        result.shouldBeNull()
        mockEngine.requestHistory.shouldBeEmpty()
    }

    @Test
    fun getThumbnail_sendsRangeAndValidatorHeaders() = runTest {
        val jpeg = createTestJpeg(200, 200)
        val doc = insertDocumentWithMetadata(size = jpeg.size.toLong(), mimeType = ContentType.Image.JPEG)
        handler = { request ->
            when (request.method.value) {
                "GET" -> respond(
                    jpeg,
                    HttpStatusCode.PartialContent,
                    headersOf(HttpHeaders.ContentRange, "bytes 0-${jpeg.size - 1}/${jpeg.size}")
                )
                else -> respond("", HttpStatusCode.NotFound)
            }
        }

        provider.getThumbnail(doc, Point(96, 96))

        val headers = mockEngine.requestHistory.single().headers
        headers[HttpHeaders.Range] shouldBe "bytes=0-${DownloadThumbnailProvider.MAX_PREFIX_SIZE - 1}"
        headers[HttpHeaders.IfMatch] shouldBe "\"${doc.eTag}\""
    }

    @Test
    fun getThumbnail_returnsThumbnail_fromCompletePrefix() = runTest {
        val jpeg = createTestJpeg(200, 200)
        val doc = insertDocumentWithMetadata(size = jpeg.size.toLong(), mimeType = ContentType.Image.JPEG)
        handler = { request ->
            when (request.method.value) {
                "GET" -> respond(
                    jpeg,
                    HttpStatusCode.PartialContent,
                    headersOf(HttpHeaders.ContentRange, "bytes 0-${jpeg.size - 1}/${jpeg.size}")
                )
                else -> respond("", HttpStatusCode.NotFound)
            }
        }

        val result = provider.getThumbnail(doc, Point(96, 96))

        result.shouldNotBeNull()
    }

    @Test
    fun getThumbnail_returnsThumbnail_whenServerIgnoresRange() = runTest {
        val jpeg = createTestJpeg(200, 200)
        val doc = insertDocumentWithMetadata(size = jpeg.size.toLong(), mimeType = ContentType.Image.JPEG)
        handler = { request ->
            when (request.method.value) {
                "GET" -> respond(jpeg, HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "image/jpeg"))
                else -> respond("", HttpStatusCode.NotFound)
            }
        }

        val result = provider.getThumbnail(doc, Point(96, 96))

        result.shouldNotBeNull()
    }

    @Test
    fun getThumbnail_returnsNull_onPreconditionFailed() = runTest {
        val doc = insertDocumentWithMetadata(size = 1, mimeType = ContentType.Image.JPEG)
        handler = { request ->
            when (request.method.value) {
                "GET" -> respond("", HttpStatusCode.PreconditionFailed)
                else -> respond("", HttpStatusCode.NotFound)
            }
        }

        val result = provider.getThumbnail(doc, Point(96, 96))

        result.shouldBeNull()
    }

    @Test
    fun getThumbnail_returnsNull_onServerError() = runTest {
        val doc = insertDocumentWithMetadata(size = 1, mimeType = ContentType.Image.JPEG)
        handler = { request ->
            when (request.method.value) {
                "GET" -> respond("", HttpStatusCode.InternalServerError)
                else -> respond("", HttpStatusCode.NotFound)
            }
        }

        val result = provider.getThumbnail(doc, Point(96, 96))

        result.shouldBeNull()
    }

    @Test
    fun getThumbnail_returnsEmbeddedThumbnail_forLargeFile() = runTest {
        val fixture = loadFixture("exif_thumbnail.jpg")
        val doc = insertDocumentWithMetadata(size = fixture.size.toLong(), mimeType = ContentType.Image.JPEG)
        handler = { request ->
            when (request.method.value) {
                "GET" -> respond(
                    fixture.copyOf(DownloadThumbnailProvider.MAX_PREFIX_SIZE),
                    HttpStatusCode.PartialContent,
                    headersOf(HttpHeaders.ContentRange, "bytes 0-${DownloadThumbnailProvider.MAX_PREFIX_SIZE - 1}/${fixture.size}")
                )
                else -> respond("", HttpStatusCode.NotFound)
            }
        }

        val result = provider.getThumbnail(doc, Point(96, 96))

        val bytes = result.shouldNotBeNull()
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size).shouldNotBeNull()
    }

    @Test
    fun getThumbnail_returnsNull_forLargeFileWithoutEmbeddedThumbnail() = runTest {
        val fixture = loadFixture("no_thumbnail.jpg")
        val doc = insertDocumentWithMetadata(size = fixture.size.toLong(), mimeType = ContentType.Image.JPEG)
        handler = { request ->
            when (request.method.value) {
                "GET" -> respond(
                    fixture.copyOf(DownloadThumbnailProvider.MAX_PREFIX_SIZE),
                    HttpStatusCode.PartialContent,
                    headersOf(HttpHeaders.ContentRange, "bytes 0-${DownloadThumbnailProvider.MAX_PREFIX_SIZE - 1}/${fixture.size}")
                )
                else -> respond("", HttpStatusCode.NotFound)
            }
        }

        val result = provider.getThumbnail(doc, Point(96, 96))

        result.shouldBeNull()
    }


    // helpers

    private fun loadFixture(name: String): ByteArray =
        InstrumentationRegistry.getInstrumentation().context.assets.open("webdav/$name").use { it.readBytes() }

    private suspend fun insertDocumentWithMetadata(size: Long, mimeType: ContentType?): WebDavDocument {
        val id = documentDao.insert(
            WebDavDocument(
                mountId = root.mountId,
                parentId = root.id,
                name = "image.jpg",
                isDirectory = false,
                size = size,
                mimeType = mimeType,
                eTag = "test-etag-${System.nanoTime()}",
                lastModified = System.currentTimeMillis()
            )
        )
        return documentDao.get(id)!!
    }

    private fun createTestJpeg(width: Int, height: Int): ByteArray {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(Color.BLUE)
        val baos = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, 100, baos)
        return baos.toByteArray()
    }

}
