/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.webdav.thumbnail

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Point
import android.media.ThumbnailUtils
import android.net.ConnectivityManager
import at.bitfire.davdroid.db.AppDatabase
import at.bitfire.davdroid.db.WebDavDocument
import at.bitfire.davdroid.webdav.DavHttpClientBuilder
import io.ktor.client.request.header
import io.ktor.client.request.prepareGet
import io.ktor.client.statement.bodyAsChannel
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.isSuccess
import io.ktor.utils.io.jvm.javaio.toInputStream
import java.io.ByteArrayOutputStream
import java.util.logging.Logger
import javax.inject.Inject

/**
 * Downloads the whole image and scales it down. Not used on metered networks.
 */
class DownloadThumbnailProvider @Inject constructor(
    private val connectivityManager: ConnectivityManager,
    private val davClientBuilder: DavHttpClientBuilder,
    private val db: AppDatabase,
    private val logger: Logger
) : ThumbnailProvider {

    override suspend fun getThumbnail(doc: WebDavDocument, sizeHint: Point): ByteArray? {
        // don't download the large images just to create a thumbnail on metered networks
        if (connectivityManager.isActiveNetworkMetered)
            return null

        val url = doc.toKtorUrl(db)
        return davClientBuilder
            .build(doc.mountId, logBody = false)
            .use { httpClient ->
                httpClient.prepareGet(url) {
                    header(HttpHeaders.Accept, ContentType.Image.Any.toString())
                }.execute { response ->
                    if (response.status.isSuccess()) {
                        val imageStream = response.bodyAsChannel().toInputStream()
                        BitmapFactory.decodeStream(imageStream)?.let { bitmap ->
                            // whole bitmap is in memory; could be improved by using a temp file or image loading library
                            toJpeg(ThumbnailUtils.extractThumbnail(bitmap, sizeHint.x, sizeHint.y))
                        }
                    } else {
                        logger.warning("Couldn't download image for thumbnail (${response.status})")
                        null
                    }
                }
            }
    }

    private fun toJpeg(bitmap: Bitmap): ByteArray {
        val baos = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, 95, baos)
        return baos.toByteArray()
    }

}
