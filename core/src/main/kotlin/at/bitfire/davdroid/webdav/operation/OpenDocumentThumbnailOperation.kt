/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.webdav.operation

import android.content.res.AssetFileDescriptor
import android.graphics.Point
import android.net.ConnectivityManager
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import at.bitfire.davdroid.db.AppDatabase
import at.bitfire.davdroid.db.WebDavDocument
import at.bitfire.davdroid.webdav.cache.ThumbnailCache
import at.bitfire.davdroid.webdav.thumbnail.ThumbnailNetworkStatus
import at.bitfire.davdroid.webdav.thumbnail.ThumbnailProvider
import at.bitfire.davdroid.webdav.thumbnail.ThumbnailProviderRegistry
import kotlinx.coroutines.async
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import java.io.FileNotFoundException
import java.util.logging.Level
import java.util.logging.Logger
import javax.inject.Inject
import kotlin.time.Duration.Companion.milliseconds

class OpenDocumentThumbnailOperation internal constructor(
    private val connectivityManager: ConnectivityManager,
    db: AppDatabase,
    private val providers: List<ThumbnailProvider>,
    private val logger: Logger,
    private val thumbnailCache: ThumbnailCache
) {

    @Inject
    constructor(
        connectivityManager: ConnectivityManager,
        db: AppDatabase,
        logger: Logger,
        thumbnailCache: ThumbnailCache,
        thumbnailProviderRegistry: ThumbnailProviderRegistry
    ) : this(connectivityManager, db, thumbnailProviderRegistry.providers, logger, thumbnailCache)

    private val documentDao = db.webDavDocumentDao()

    /**
     * Opens a cached thumbnail or generates it using a supporting provider.
     *
     * @param documentId ID of the document
     * @param sizeHint   preferred thumbnail size
     * @param signal     cancellation signal; null is rejected
     * @return thumbnail file descriptor, or null if no thumbnail is available
     */
    suspend operator fun invoke(
        documentId: String,
        sizeHint: Point,
        signal: CancellationSignal?
    ): AssetFileDescriptor? {
        logger.info("openDocumentThumbnail documentId=$documentId sizeHint=$sizeHint signal=$signal")

        if (signal == null) {
            logger.warning("openDocumentThumbnail without cancellationSignal causes too much problems, please fix calling app")
            return null
        }

        val doc = documentDao.get(documentId.toLong()) ?: throw FileNotFoundException()

        val docCacheKey = doc.cacheKey()
        if (docCacheKey == null) {
            logger.warning("openDocumentThumbnail won't generate thumbnails when document state (ETag/Last-Modified) is unknown")
            return null
        }

        val thumbFile = thumbnailCache.get(docCacheKey, sizeHint) {
            createThumbnail(doc, sizeHint, signal)
        }

        if (thumbFile != null)
            return AssetFileDescriptor(
                ParcelFileDescriptor.open(thumbFile, ParcelFileDescriptor.MODE_READ_ONLY),
                0, thumbFile.length()
            )

        return null
    }

    private suspend fun createThumbnail(doc: WebDavDocument, sizeHint: Point, signal: CancellationSignal): ByteArray? {
        // data saver only applies to metered networks
        val status = ThumbnailNetworkStatus.of(
            isMetered = connectivityManager.isActiveNetworkMetered,
            dataSaverActive = connectivityManager.restrictBackgroundStatus != ConnectivityManager.RESTRICT_BACKGROUND_STATUS_DISABLED
        )
        if (status == ThumbnailNetworkStatus.DATA_SAVER_BLOCKED)
            return null

        return try {
            withTimeout(THUMBNAIL_TIMEOUT_MS.milliseconds) {
                val thumbnail = async {
                    // ask supporting providers in order of preference; a failing provider doesn't stop the others
                    for (provider in providers.filter { status == ThumbnailNetworkStatus.UNRESTRICTED || !it.requiresUnmeteredNetwork })
                        try {
                            if (provider.supports(doc))
                                provider.getThumbnail(doc, sizeHint)?.let { thumbnail ->
                                    logger.fine("Got thumbnail for #${doc.id} from ${provider.javaClass.simpleName}")
                                    return@async thumbnail
                                }
                        } catch (e: Exception) {
                            ensureActive()  // don't continue when cancelled

                            logger.log(Level.WARNING, "${provider.javaClass.simpleName} couldn't get thumbnail", e)
                        }
                    null
                }
                signal.setOnCancelListener {
                    logger.fine("Cancelling thumbnail generation for #${doc.id}")
                    thumbnail.cancel()
                }
                thumbnail.await()
            }
        } catch (e: Exception) {
            logger.log(Level.WARNING, "Couldn't generate thumbnail", e)
            null
        }
    }


    companion object {

        const val THUMBNAIL_TIMEOUT_MS = 15000L

    }

}
