/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.webdav.thumbnail

import android.content.Context
import android.graphics.Point
import at.bitfire.dav4jvm.ktor.DavResource
import at.bitfire.dav4jvm.ktor.exception.HttpException
import at.bitfire.davdroid.db.AppDatabase
import at.bitfire.davdroid.db.WebDavDocument
import at.bitfire.davdroid.webdav.DavHttpClientBuilder
import coil3.ImageLoader
import dagger.hilt.android.qualifiers.ApplicationContext
import io.ktor.client.statement.bodyAsBytes
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.util.logging.Level
import java.util.logging.Logger
import javax.inject.Inject

/**
 * Downloads the full image and rescales it to a thumbnail.
 * Only used as fallback when [EmbeddedThumbnailProvider] returns null.
 * Requires an unmetered network because full images can be large.
 */
class RescaleThumbnailProvider @Inject constructor(
    @ApplicationContext context: Context,
    imageLoader: ImageLoader,
    private val davClientBuilder: DavHttpClientBuilder,
    private val db: AppDatabase,
    private val logger: Logger
) : CoilThumbnailProvider(context, imageLoader) {

    override val requiresUnmeteredNetwork = true

    override suspend fun getThumbnail(doc: WebDavDocument, sizeHint: Point): ByteArray? {
        val url = doc.toKtorUrl(db)
        return davClientBuilder.build(doc.mountId, logBody = false).use { httpClient ->
            try {
                val headers = doc.toDocumentState()?.conditionalHeaders()
                DavResource(httpClient, url).get(headers) { response ->
                    val bytes = response.bodyAsBytes()
                    decode(bytes, sizeHint)?.toJpeg()
                }
            } catch (e: HttpException) {
                currentCoroutineContext().ensureActive()
                when (e.statusCode) {
                    412 -> logger.warning("Document ${doc.id} changed while generating thumbnail")
                    else -> logger.log(Level.WARNING, "Couldn't download image for thumbnail", e)
                }
                null
            }
        }
    }

}
