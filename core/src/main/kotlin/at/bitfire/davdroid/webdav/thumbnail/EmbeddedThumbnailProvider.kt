/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.webdav.thumbnail

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Matrix
import android.graphics.Point
import androidx.exifinterface.media.ExifInterface
import at.bitfire.dav4jvm.ktor.DavResource
import at.bitfire.dav4jvm.ktor.exception.HttpException
import at.bitfire.davdroid.db.AppDatabase
import at.bitfire.davdroid.db.WebDavDocument
import at.bitfire.davdroid.webdav.DavHttpClientBuilder
import coil3.ImageLoader
import dagger.hilt.android.qualifiers.ApplicationContext
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsChannel
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.utils.io.readBuffer
import kotlinx.io.readByteArray
import java.io.ByteArrayInputStream
import java.util.logging.Level
import java.util.logging.Logger
import javax.inject.Inject

/**
 * Downloads at most the first [MAX_FETCH_SIZE] bytes of an image and decodes them to a thumbnail.
 */
class EmbeddedThumbnailProvider @Inject constructor(
    @ApplicationContext context: Context,
    imageLoader: ImageLoader,
    private val davClientBuilder: DavHttpClientBuilder,
    private val db: AppDatabase,
    private val logger: Logger
) : CoilThumbnailProvider(context, imageLoader) {

    override suspend fun getThumbnail(doc: WebDavDocument, sizeHint: Point): ByteArray? {
        val url = doc.toKtorUrl(db)
        return davClientBuilder.build(doc.mountId, logBody = false).use { httpClient ->
            try {
                val headers = doc.toDocumentState()?.conditionalHeaders()
                DavResource(httpClient, url).getRange(0, MAX_FETCH_SIZE, headers) { response ->
                    // 206 as requested, or 200 when the server ignores Range: read at most the window, never more
                    val beginning = response.bodyAsChannel().readBuffer(MAX_FETCH_SIZE.toLong()).readByteArray()
                    val fileComplete = isCompleteFile(response, beginning.size, doc.size)

                    // use the whole image if we have it, otherwise its embedded thumbnail
                    val bitmap = if (fileComplete)
                        decode(beginning, sizeHint)
                    else
                        extractThumbnail(beginning, sizeHint)

                    // encode as JPEG
                    bitmap?.toJpeg()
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
        val bitmap = exif.thumbnailBytes?.let { decode(it, sizeHint) } ?: return null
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

    companion object {

        /** Maximum number of bytes downloaded for one thumbnail. */
        const val MAX_FETCH_SIZE = 128 * 1024

    }

}
