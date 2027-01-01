/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.webdav.thumbnail

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Point
import android.os.Build
import coil3.ImageLoader
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import dagger.hilt.android.qualifiers.ApplicationContext
import io.ktor.http.ContentType

abstract class CoilThumbnailProvider(
    @ApplicationContext protected val context: Context,
    protected val imageLoader: ImageLoader
) : ThumbnailProvider {

    private val supportedFormats = FORMATS.filter { format ->
        format.minSdk <= Build.VERSION.SDK_INT
    }

    override val supportedFileExtensions: Set<String> =
        supportedFormats.map { format -> format.extension }.toSet()

    override val supportedMimeTypes: Set<ContentType> =
        supportedFormats.flatMap { format -> format.mimeTypes }.toSet()

    /**
     * Decodes image data to a bitmap using Coil.
     *
     * @param bytes     encoded image data
     * @param sizeHint  preferred dimensions (the result may be smaller)
     * @return decoded bitmap, or null if the data can't be decoded
     */
    protected suspend fun decode(bytes: ByteArray, sizeHint: Point): Bitmap? {
        val result = imageLoader.execute(
            ImageRequest.Builder(context)
                .data(bytes)
                .size(sizeHint.x, sizeHint.y)
                .allowHardware(false)               // Bitmap.compress() requires CPU-readable pixels
                .memoryCachePolicy(CachePolicy.DISABLED)    // result is compressed to bytes, caching happens there
                .build()
        )
        return (result as? SuccessResult)?.image?.toBitmap()
    }

    protected data class Format(
        val extension: String,
        val mimeTypes: Set<ContentType>,
        val minSdk: Int
    )

    protected companion object {
        // Format API levels: https://developer.android.com/media/platform/supported-formats
        val FORMATS = listOf(
            Format(".bmp", setOf(
                ContentType.Image.BMP,
                ContentType.parse("image/x-bmp"),
                ContentType.parse("image/x-ms-bmp")
            ), 0),
            Format(".gif", setOf(ContentType.Image.GIF), 0),
            Format(".jpg", setOf(ContentType.Image.JPEG), 0),
            Format(".jpeg", setOf(ContentType.Image.JPEG), 0),
            Format(".png", setOf(ContentType.Image.PNG), 0),
            Format(".webp", setOf(ContentType.Image.WEBP), 0),
            Format(".heic", setOf(ContentType.Image.HEIC), Build.VERSION_CODES.P),
            Format(".heif", setOf(ContentType.Image.HEIF), Build.VERSION_CODES.P),
            Format(".avif", setOf(ContentType.Image.AVIF), Build.VERSION_CODES.S)
        )
    }

}
