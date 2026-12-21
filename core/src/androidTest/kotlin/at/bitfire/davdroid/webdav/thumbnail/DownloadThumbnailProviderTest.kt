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
import java.nio.ByteBuffer
import java.nio.ByteOrder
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
            ContentType.parse("image/bmp"),
            ContentType.parse("image/x-bmp"),
            ContentType.parse("image/x-ms-bmp"),
            ContentType.Image.GIF,
            ContentType.Image.JPEG,
            ContentType.Image.PNG,
            ContentType.Image.WEBP
        )
        val heicMimeType = ContentType.parse("image/heic")
        val heifMimeType = ContentType.parse("image/heif")
        val avifMimeType = ContentType.parse("image/avif")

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

        private val largeJpeg by lazy {
            val tinyJpeg = Base64.decode(TINY_GRAY_JPEG_BASE64, Base64.DEFAULT)
            tinyJpeg + ByteArray(DownloadThumbnailProvider.MAX_FETCH_SIZE + 1 - tinyJpeg.size)
        }
        private val largeJpegWithThumbnail by lazy {
            addExifThumbnail(largeJpeg, createTestJpeg(1, 1, Color.RED))
        }

        private fun createTestJpeg(width: Int, height: Int, color: Int = Color.BLUE): ByteArray {
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            bitmap.eraseColor(color)
            val baos = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.JPEG, 100, baos)
            return baos.toByteArray()
        }

        private fun addExifThumbnail(jpeg: ByteArray, thumbnail: ByteArray): ByteArray {
            // IFD0 points to IFD1; IFD1 points to the thumbnail at TIFF offset 56.
            val tiff = ByteBuffer.allocate(56 + thumbnail.size).order(ByteOrder.LITTLE_ENDIAN)
            tiff.put(byteArrayOf(0x49, 0x49, 0x2a, 0x00))
            tiff.putInt(8)
            tiff.putShort(1.toShort())
            tiff.putShort(0x0112.toShort())     // orientation
            tiff.putShort(3.toShort())          // SHORT
            tiff.putInt(1)
            tiff.putShort(1.toShort())
            tiff.putShort(0.toShort())
            tiff.putInt(26)                     // IFD1 offset
            tiff.putShort(2.toShort())
            tiff.putShort(0x0201.toShort())     // JPEG thumbnail offset
            tiff.putShort(4.toShort())          // LONG
            tiff.putInt(1)
            tiff.putInt(56)
            tiff.putShort(0x0202.toShort())     // JPEG thumbnail length
            tiff.putShort(4.toShort())
            tiff.putInt(1)
            tiff.putInt(thumbnail.size)
            tiff.putInt(0)
            tiff.put(thumbnail)

            val payload = byteArrayOf(0x45, 0x78, 0x69, 0x66, 0x00, 0x00) + tiff.array()
            val segment = ByteBuffer.allocate(payload.size + 4).order(ByteOrder.BIG_ENDIAN)
            segment.putShort(0xffe1.toShort())
            segment.putShort((payload.size + 2).toShort())
            segment.put(payload)

            return jpeg.copyOfRange(0, 2) + segment.array() + jpeg.copyOfRange(2, jpeg.size)
        }

    }

}
