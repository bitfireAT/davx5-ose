/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.webdav.thumbnail

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Matrix
import android.graphics.Point
import android.os.Build
import androidx.exifinterface.media.ExifInterface
import at.bitfire.dav4jvm.HttpUtils
import at.bitfire.dav4jvm.ktor.DavResource
import at.bitfire.dav4jvm.ktor.exception.HttpException
import at.bitfire.davdroid.db.AppDatabase
import at.bitfire.davdroid.db.WebDavDocument
import at.bitfire.davdroid.webdav.DavHttpClientBuilder
import coil3.ImageLoader
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import dagger.hilt.android.qualifiers.ApplicationContext
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsChannel
import io.ktor.http.ContentType
import io.ktor.http.Headers
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.utils.io.readBuffer
import kotlinx.io.readByteArray
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.time.Instant
import java.util.logging.Level
import java.util.logging.Logger
import javax.inject.Inject

/**
 * Downloads at most the first [MAX_FETCH_SIZE] bytes of an image and decodes them to a thumbnail.
 */
class DownloadThumbnailProvider @Inject constructor(
    @ApplicationContext private val context: Context,
    private val davClientBuilder: DavHttpClientBuilder,
    private val db: AppDatabase,
    private val imageLoader: ImageLoader,
    private val logger: Logger
) : ThumbnailProvider {

    private val supportedFormats = FORMATS.filter { format ->
        format.minSdk <= Build.VERSION.SDK_INT
    }

    override val supportedFileExtensions: Set<String> =
        supportedFormats.map { format -> format.extension }.toSet()

    override val supportedMimeTypes: Set<ContentType> =
        supportedFormats.flatMap { format -> format.mimeTypes }.toSet()

    override suspend fun getThumbnail(doc: WebDavDocument, sizeHint: Point): ByteArray? {
        val url = doc.toKtorUrl(db)
        return davClientBuilder.build(doc.mountId, logBody = false).use { httpClient ->
            try {
                DavResource(httpClient, url).getRange(0, MAX_FETCH_SIZE, requestHeaders(doc)) { response ->
                    // 206 as requested, or 200 when the server ignores Range: read at most the window, never more
                    val beginning = response.bodyAsChannel().readBuffer(MAX_FETCH_SIZE.toLong()).readByteArray()
                    val fileComplete = isCompleteFile(response, beginning.size, doc.size)

                    // use the whole image if we have it, otherwise its embedded thumbnail
                    val bitmap = if (fileComplete)
                        decodeBitmap(beginning, sizeHint)
                    else
                        extractThumbnail(beginning, sizeHint)

                    // encode as JPEG
                    bitmap?.let { toJpeg(it) }
                }
            } catch (e: HttpException) {
                when (e.statusCode) {
                    412 -> logger.warning("Document ${doc.id} changed while generating thumbnail")
                    else -> logger.log(Level.WARNING, "Couldn't download image prefix for thumbnail", e)
                }
                null
            }
        }
    }

    private fun isCompleteFile(response: HttpResponse, bytesRead: Int, docSize: Long?): Boolean {
        val contentRangeTotal = response.headers[HttpHeaders.ContentRange]
            ?.substringAfterLast('/')
            ?.toLongOrNull()
        val responseSize = when {
            contentRangeTotal != null -> contentRangeTotal
            response.status != HttpStatusCode.PartialContent ->
                response.headers[HttpHeaders.ContentLength]?.toLongOrNull()
            else -> null
        }
        // response totals win; otherwise only a short read or known size proves completeness
        return when {
            responseSize != null -> responseSize <= bytesRead
            bytesRead < MAX_FETCH_SIZE -> true
            docSize != null -> docSize <= bytesRead
            else -> false
        }
    }

    /** Returns the upright embedded EXIF thumbnail from [beginning], or null if absent or unreadable. */
    private suspend fun extractThumbnail(beginning: ByteArray, sizeHint: Point): Bitmap? {
        val exif = try {
            ExifInterface(ByteArrayInputStream(beginning))
        } catch (e: Exception) {
            logger.fine("Couldn't read EXIF data from image prefix: $e")
            return null
        }
        val bitmap = exif.thumbnailBytes?.let { decodeBitmap(it, sizeHint) } ?: return null
        return applyOrientation(bitmap, exif)
    }

    /** Coil can't do this for embedded thumbnails because the orientation is only stored in the main image. */
    private fun applyOrientation(bitmap: Bitmap, exif: ExifInterface): Bitmap {
        val matrix = Matrix().apply {
            if (exif.isFlipped)
                postScale(-1f, 1f)
            postRotate(exif.rotationDegrees.toFloat())
        }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    private fun requestHeaders(doc: WebDavDocument): Headers = Headers.build {
        doc.eTag?.let { eTag ->
            append(HttpHeaders.IfMatch, "\"$eTag\"")
        } ?: doc.lastModified?.let { lastModified ->
            append(HttpHeaders.IfUnmodifiedSince, HttpUtils.formatDate(Instant.ofEpochMilli(lastModified)))
        }
    }

    private suspend fun decodeBitmap(bytes: ByteArray, sizeHint: Point): Bitmap? {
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

    private fun toJpeg(bitmap: Bitmap): ByteArray {
        val baos = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, 95, baos)
        return baos.toByteArray()
    }


    companion object {

        /** Maximum number of bytes downloaded for one thumbnail. */
        const val MAX_FETCH_SIZE = 128 * 1024

        private data class Format(
            val extension: String,
            val mimeTypes: Set<ContentType>,
            val minSdk: Int
        )

        // Format API levels: https://developer.android.com/media/platform/supported-formats
        private val FORMATS = listOf(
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
