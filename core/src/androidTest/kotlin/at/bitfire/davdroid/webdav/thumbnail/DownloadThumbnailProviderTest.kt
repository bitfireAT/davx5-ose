/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.webdav.thumbnail

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Point
import android.os.Build
import android.util.Base64
import at.bitfire.davdroid.webdav.operation.WebDavOperationTest
import dagger.hilt.android.testing.BindValue
import dagger.hilt.android.testing.HiltAndroidTest
import io.kotest.assertions.assertSoftly
import io.kotest.matchers.ints.shouldBeGreaterThan
import io.kotest.matchers.ints.shouldBeLessThan
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.ktor.client.engine.mock.respond
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import org.junit.Test
import java.io.ByteArrayOutputStream
import javax.inject.Inject

@HiltAndroidTest
class DownloadThumbnailProviderTest : WebDavOperationTest() {

    @Inject
    lateinit var provider: DownloadThumbnailProvider

    @BindValue
    @JvmField
    val httpClientBuilder = mockHttpClientBuilder()

    @Test
    fun supportedFormats_includePlatformFormatsForCurrentApi() {
        val baseExtensions = setOf(".bmp", ".gif", ".jpg", ".jpeg", ".png", ".webp")
        val baseMimeTypes = setOf(
            ContentType.Image.BMP,
            ContentType.parse("image/x-bmp"),
            ContentType.parse("image/x-ms-bmp"),
            ContentType.Image.GIF,
            ContentType.Image.JPEG,
            ContentType.Image.PNG,
            ContentType.Image.WEBP
        )
        val heicMimeType = ContentType.Image.HEIC
        val heifMimeType = ContentType.Image.HEIF
        val avifMimeType = ContentType.Image.AVIF

        val extensions = provider.supportedFileExtensions
        val mimeTypes = provider.supportedMimeTypes

        extensions.containsAll(baseExtensions) shouldBe true
        mimeTypes.containsAll(baseMimeTypes) shouldBe true
        extensions.contains(".heic") shouldBe (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P)
        extensions.contains(".heif") shouldBe (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P)
        mimeTypes.contains(heicMimeType) shouldBe (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P)
        mimeTypes.contains(heifMimeType) shouldBe (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P)
        extensions.contains(".avif") shouldBe (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S)
        mimeTypes.contains(avifMimeType) shouldBe (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S)
    }

    @Test
    fun getThumbnail_decodesImageBytesRegardlessOfMetadata() = runTest {
        val jpeg = createTestJpeg(200, 200)
        val doc = insertDocumentWithMetadata(
            size = jpeg.size.toLong(),
            mimeType = ContentType.Video.MP4,
            name = "video.mp4"
        )
        handler = { request ->
            when (request.method.value) {
                "GET" -> respond(jpeg, HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "image/jpeg"))
                else -> respond("", HttpStatusCode.NotFound)
            }
        }

        val result = provider.getThumbnail(doc, Point(96, 96))

        result.shouldNotBeNull()
        mockEngine.requestHistory.size shouldBe 1
    }

    @Test
    fun getThumbnail_fetchesJpegWithOctetStreamMimeType() = runTest {
        val jpeg = createTestJpeg(200, 200)
        val doc = insertDocumentWithMetadata(
            size = jpeg.size.toLong(),
            mimeType = ContentType.Application.OctetStream,
            name = "image.jpg"
        )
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
        mockEngine.requestHistory.size shouldBe 1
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
        headers[HttpHeaders.Range] shouldBe "bytes=0-${DownloadThumbnailProvider.MAX_FETCH_SIZE - 1}"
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
        val fixture = largeJpegWithThumbnail
        val doc = insertDocumentWithMetadata(size = fixture.size.toLong(), mimeType = ContentType.Image.JPEG)
        handler = { request ->
            when (request.method.value) {
                "GET" -> respond(
                    fixture.copyOf(DownloadThumbnailProvider.MAX_FETCH_SIZE),
                    HttpStatusCode.PartialContent,
                    headersOf(HttpHeaders.ContentRange, "bytes 0-${DownloadThumbnailProvider.MAX_FETCH_SIZE - 1}/${fixture.size}")
                )
                else -> respond("", HttpStatusCode.NotFound)
            }
        }

        val result = provider.getThumbnail(doc, Point(96, 96))

        assertRedEmbeddedThumbnail(result)
    }

    @Test
    fun getThumbnail_returnsEmbeddedThumbnail_forLargeFileWithUnknownSize() = runTest {
        val fixture = largeJpegWithThumbnail
        val doc = insertDocumentWithMetadata(size = null, mimeType = ContentType.Image.JPEG)
        handler = { request ->
            when (request.method.value) {
                "GET" -> respond(
                    fixture,
                    HttpStatusCode.OK,
                    headersOf(HttpHeaders.ContentLength, fixture.size.toString())
                )
                else -> respond("", HttpStatusCode.NotFound)
            }
        }

        val result = provider.getThumbnail(doc, Point(96, 96))

        assertRedEmbeddedThumbnail(result)
    }

    @Test
    fun getThumbnail_returnsEmbeddedThumbnail_forLargeFileWithStaleSize() = runTest {
        val fixture = largeJpegWithThumbnail
        val doc = insertDocumentWithMetadata(size = 1, mimeType = ContentType.Image.JPEG)
        handler = { request ->
            when (request.method.value) {
                "GET" -> respond(
                    fixture.copyOf(DownloadThumbnailProvider.MAX_FETCH_SIZE),
                    HttpStatusCode.PartialContent,
                    headersOf(HttpHeaders.ContentRange, "bytes 0-${DownloadThumbnailProvider.MAX_FETCH_SIZE - 1}/${fixture.size}")
                )
                else -> respond("", HttpStatusCode.NotFound)
            }
        }

        val result = provider.getThumbnail(doc, Point(96, 96))

        assertRedEmbeddedThumbnail(result)
    }

    @Test
    fun getThumbnail_rotatesEmbeddedThumbnail_accordingToExifOrientation() = runTest {
        val fixture = largeRotatedJpegWithThumbnail
        val doc = insertDocumentWithMetadata(size = fixture.size.toLong(), mimeType = ContentType.Image.JPEG)
        handler = { request ->
            when (request.method.value) {
                "GET" -> respond(
                    fixture.copyOf(DownloadThumbnailProvider.MAX_FETCH_SIZE),
                    HttpStatusCode.PartialContent,
                    headersOf(HttpHeaders.ContentRange, "bytes 0-${DownloadThumbnailProvider.MAX_FETCH_SIZE - 1}/${fixture.size}")
                )
                else -> respond("", HttpStatusCode.NotFound)
            }
        }

        val result = provider.getThumbnail(doc, Point(96, 96))

        val bytes = result.shouldNotBeNull()
        assertSoftly(BitmapFactory.decodeByteArray(bytes, 0, bytes.size).shouldNotBeNull()) {
            height shouldBeGreaterThan width
            Color.red(getPixel(width / 2, height / 8)) shouldBeGreaterThan 200
            Color.red(getPixel(width / 2, height * 7 / 8)) shouldBeLessThan 50
        }
    }

    @Test
    fun getThumbnail_returnsNull_forLargeFileWithoutEmbeddedThumbnail() = runTest {
        val fixture = largeJpeg
        val doc = insertDocumentWithMetadata(size = fixture.size.toLong(), mimeType = ContentType.Image.JPEG)
        handler = { request ->
            when (request.method.value) {
                "GET" -> respond(
                    fixture.copyOf(DownloadThumbnailProvider.MAX_FETCH_SIZE),
                    HttpStatusCode.PartialContent,
                    headersOf(HttpHeaders.ContentRange, "bytes 0-${DownloadThumbnailProvider.MAX_FETCH_SIZE - 1}/${fixture.size}")
                )
                else -> respond("", HttpStatusCode.NotFound)
            }
        }

        val result = provider.getThumbnail(doc, Point(96, 96))

        result.shouldBeNull()
    }

    private fun assertRedEmbeddedThumbnail(result: ByteArray?) {
        val bytes = result.shouldNotBeNull()
        val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size).shouldNotBeNull()
        val center = bitmap.getPixel(bitmap.width / 2, bitmap.height / 2)
        (Color.red(center) > 150 && Color.green(center) < 100 && Color.blue(center) < 100) shouldBe true
    }

    companion object {

        private const val TINY_GRAY_JPEG_BASE64 =
            "/9j/4AAQSkZJRgABAQAAAQABAAD/2wBDAAgGBgcGBQgHBwcJCQgKDBQNDAsLDBkSEw8UHRofHh0aHBwgJC4nICIsIxwcKDcpLDAxNDQ0Hyc5PTgyPC4zNDL/wAALCAABAAEBAREA/8QAFAABAAAAAAAAAAAAAAAAAAAAAP/EABQQAQAAAAAAAAAAAAAAAAAAAAD/2gAIAQEAAD8AP//Z"

        /** Gray main image with a red embedded EXIF thumbnail. */
        private const val TINY_EXIF_JPEG_BASE64 =
            "/9j/4QFgRXhpZgAASUkqAAgAAAABABIBAwABAAAAAQAAABoAAAACAAECBAABAAAAOAAAAAICBAABAAAAIAEAAAAAAAD/2P/gABBKRklGAAEBAAABAAEAAP/bAEMACAYGBwYFCAcHBwkJCAoMFA0MCwsMGRITDxQdGh8eHRocHCAkLicgIiwjHBwoNyksMDE0NDQfJzk9ODI8LjM0Mv/bAEMBCQkJDAsMGA0NGDIhHCEyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMv/AABEIAAEAAQMBIgACEQEDEQH/xAAVAAEBAAAAAAAAAAAAAAAAAAAABv/EABQQAQAAAAAAAAAAAAAAAAAAAAD/xAAVAQEBAAAAAAAAAAAAAAAAAAAGB//EABQRAQAAAAAAAAAAAAAAAAAAAAD/2gAMAwEAAhEDEQA/AIsAZXF//9n/4AAQSkZJRgABAQAAAQABAAD/2wBDAAgGBgcGBQgHBwcJCQgKDBQNDAsLDBkSEw8UHRofHh0aHBwgJC4nICIsIxwcKDcpLDAxNDQ0Hyc5PTgyPC4zNDL/wAALCAABAAEBAREA/8QAFAABAAAAAAAAAAAAAAAAAAAAAP/EABQQAQAAAAAAAAAAAAAAAAAAAAD/2gAIAQEAAD8AP//Z"

        /** Embedded 16x8 EXIF thumbnail (left half white, right half black), to be rotated by 90° clockwise. */
        private const val TINY_ROTATED_EXIF_JPEG_BASE64 =
            "/9j/4QDiRXhpZgAASUkqAAgAAAABABIBAwABAAAABgAAABoAAAACAAECBAABAAAAOAAAAAICBAABAAAAogAAAAAAAAD/2P/gABBKRklGAAEBAAABAAEAAP/bAEMAEAsMDgwKEA4NDhIREBMYKBoYFhYYMSMlHSg6Mz08OTM4N0BIXE5ARFdFNzhQbVFXX2JnaGc+TXF5cGR4XGVnY//AAAsIAAgAEAEBEQD/xAAVAAEBAAAAAAAAAAAAAAAAAAAHCP/EABQQAQAAAAAAAAAAAAAAAAAAAAD/2gAIAQEAAD8AQE/v/9n/4AAQSkZJRgABAQAAAQABAAD/2wBDABALDA4MChAODQ4SERATGCgaGBYWGDEjJR0oOjM9PDkzODdASFxOQERXRTc4UG1RV19iZ2hnPk1xeXBkeFxlZ2P/wAALCAABAAEBAREA/8QAFAABAAAAAAAAAAAAAAAAAAAAAP/EABQQAQAAAAAAAAAAAAAAAAAAAAD/2gAIAQEAAD8AP//Z"

        private val largeJpeg by lazy { paddedJpeg(TINY_GRAY_JPEG_BASE64) }
        private val largeJpegWithThumbnail by lazy { paddedJpeg(TINY_EXIF_JPEG_BASE64) }
        private val largeRotatedJpegWithThumbnail by lazy { paddedJpeg(TINY_ROTATED_EXIF_JPEG_BASE64) }

        private fun paddedJpeg(base64: String): ByteArray {
            val tinyJpeg = Base64.decode(base64, Base64.DEFAULT)
            return tinyJpeg + ByteArray(DownloadThumbnailProvider.MAX_FETCH_SIZE + 1 - tinyJpeg.size)
        }

        private fun createTestJpeg(width: Int, height: Int, color: Int = Color.BLUE): ByteArray {
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            bitmap.eraseColor(color)
            val baos = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.JPEG, 100, baos)
            return baos.toByteArray()
        }

    }

}
