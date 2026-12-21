/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.webdav.thumbnail

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Point
import android.net.ConnectivityManager
import androidx.exifinterface.media.ExifInterface
import at.bitfire.dav4jvm.HttpUtils
import at.bitfire.dav4jvm.ktor.DavResource
import at.bitfire.dav4jvm.ktor.exception.HttpException
import at.bitfire.davdroid.db.AppDatabase
import at.bitfire.davdroid.db.WebDavDocument
import at.bitfire.davdroid.util.DavUtils
import at.bitfire.davdroid.webdav.DavHttpClientBuilder
import coil3.ImageLoader
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import dagger.hilt.android.qualifiers.ApplicationContext
import io.ktor.client.statement.bodyAsChannel
import io.ktor.http.ContentType
import io.ktor.http.Headers
import io.ktor.http.HttpHeaders
import io.ktor.utils.io.jvm.javaio.toInputStream
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.time.Instant
import java.util.logging.Logger
import javax.inject.Inject

/**
 * Downloads at most the first [MAX_PREFIX_SIZE] bytes of an image and decodes them to a thumbnail.
 * Not used when data saver is enabled.
 */
class DownloadThumbnailProvider @Inject constructor(
    private val connectivityManager: ConnectivityManager,
    @ApplicationContext private val context: Context,
    private val davClientBuilder: DavHttpClientBuilder,
    private val db: AppDatabase,
    private val imageLoader: ImageLoader,
    private val logger: Logger
) : ThumbnailProvider {

    companion object {
        /** Maximum number of bytes downloaded for one thumbnail. */
        const val MAX_PREFIX_SIZE = 128 * 1024
    }

    override suspend fun getThumbnail(doc: WebDavDocument, sizeHint: Point): ByteArray? {
        // bounded traffic is only acceptable when data saver is not enabled
        if (connectivityManager.restrictBackgroundStatus == ConnectivityManager.RESTRICT_BACKGROUND_STATUS_ENABLED)
            return null

        // a prefix can only generate thumbnails for images
        if (doc.mimeType != null && !doc.mimeType.match(ContentType.Image.Any))
            return null

        val url = doc.toKtorUrl(db)
        return davClientBuilder.build(doc.mountId, logBody = false).use { httpClient ->
            try {
                DavResource(httpClient, url).getRange(0, MAX_PREFIX_SIZE, requestHeaders(doc)) { response ->
                    // 206 as requested, or 200 when the server ignores Range: read at most the window, never more
                    val prefix = response.bodyAsChannel().toInputStream().use { it.readNBytes(MAX_PREFIX_SIZE) }
                    // the whole file is in the window when its known size fits (server may have sent less)
                    val fileComplete = doc.size == null || doc.size <= prefix.size
                    val bytes = if (fileComplete) prefix else embeddedThumbnail(prefix) ?: return@getRange null
                    val bitmap = decodeBitmap(bytes, sizeHint) ?: return@getRange null
                    toJpeg(bitmap)
                }
            } catch (e: HttpException) {
                when (e.statusCode) {
                    412 -> logger.fine("Document ${doc.id} changed while generating thumbnail")
                    else -> logger.warning("Couldn't download image prefix for thumbnail (${e.statusCode})")
                }
                null
            }
        }
    }

    /**
     * Returns the embedded EXIF thumbnail from the prefix, or null if there is none or it can't be read
     * (e.g. when it reaches beyond [MAX_PREFIX_SIZE]).
     */
    private fun embeddedThumbnail(prefix: ByteArray): ByteArray? =
        try {
            ExifInterface(ByteArrayInputStream(prefix)).thumbnailBytes
        } catch (e: Exception) {
            logger.fine("Couldn't read embedded thumbnail from image prefix: $e")
            null
        }

    private fun requestHeaders(doc: WebDavDocument): Headers = Headers.build {
        append(HttpHeaders.Accept, DavUtils.acceptAnything(preferred = doc.mimeType))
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
                .allowHardware(false)     // software bitmap required for compressing it to JPEG
                .memoryCachePolicy(CachePolicy.DISABLED)     // result is compressed to bytes, caching happens there
                .build()
        )
        return (result as? SuccessResult)?.image?.toBitmap()
    }

    private fun toJpeg(bitmap: Bitmap): ByteArray {
        val baos = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, 95, baos)
        return baos.toByteArray()
    }

}
