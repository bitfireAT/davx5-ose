/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.webdav.thumbnail

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Point
import android.os.Build
import at.bitfire.davdroid.db.WebDavDocument
import at.bitfire.davdroid.webdav.operation.WebDavOperationTest
import coil3.ImageLoader
import dagger.hilt.android.testing.HiltAndroidTest
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.ktor.http.ContentType
import kotlinx.coroutines.test.runTest
import org.junit.Test
import java.io.ByteArrayOutputStream
import javax.inject.Inject

@HiltAndroidTest
class CoilThumbnailProviderTest : WebDavOperationTest() {

    @Inject
    lateinit var imageLoader: ImageLoader

    private val provider by lazy {
        TestCoilThumbnailProvider(context, imageLoader)
    }

    @Test
    fun supportedFormats_includeBaseFormatsForAllApiLevels() {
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

        provider.supportedFileExtensions.containsAll(baseExtensions) shouldBe true
        provider.supportedMimeTypes.containsAll(baseMimeTypes) shouldBe true
    }

    @Test
    fun supportedFormats_includeHeicHeifOnlyOnApi28Plus() {
        provider.supportedFileExtensions.contains(".heic") shouldBe
            (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P)
        provider.supportedFileExtensions.contains(".heif") shouldBe
            (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P)
        provider.supportedMimeTypes.contains(ContentType.Image.HEIC) shouldBe
            (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P)
        provider.supportedMimeTypes.contains(ContentType.Image.HEIF) shouldBe
            (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P)
    }

    @Test
    fun supportedFormats_includeAvifOnlyOnApi31Plus() {
        provider.supportedFileExtensions.contains(".avif") shouldBe
            (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S)
        provider.supportedMimeTypes.contains(ContentType.Image.AVIF) shouldBe
            (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S)
    }

    @Test
    fun decode_decodesJpegToBitmap() = runTest {
        val jpeg = createTestJpeg(200, 200)

        val bitmap = provider.publicDecode(jpeg, Point(96, 96))

        bitmap.shouldNotBeNull()
        bitmap.width shouldBe 96
        bitmap.height shouldBe 96
    }

    @Test
    fun decode_returnsNull_forInvalidBytes() = runTest {
        val invalidBytes = byteArrayOf(0x00, 0x01, 0x02, 0x03)

        val bitmap = provider.publicDecode(invalidBytes, Point(96, 96))

        bitmap shouldBe null
    }

    private fun createTestJpeg(width: Int, height: Int, color: Int = Color.BLUE): ByteArray {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(color)
        val baos = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, 100, baos)
        return baos.toByteArray()
    }

    /** Minimal concrete subclass to test the abstract base class. */
    private class TestCoilThumbnailProvider(
        context: Context,
        imageLoader: ImageLoader
    ) : CoilThumbnailProvider(context, imageLoader) {
        override suspend fun getThumbnail(doc: WebDavDocument, sizeHint: Point): ByteArray? = null

        suspend fun publicDecode(bytes: ByteArray, sizeHint: Point): Bitmap? =
            decode(bytes, sizeHint)
    }

}
