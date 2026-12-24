/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.webdav.thumbnail

import android.graphics.Bitmap
import android.graphics.Point
import android.media.MediaMetadataRetriever
import android.os.Build
import android.os.ParcelFileDescriptor
import androidx.annotation.ChecksSdkIntAtLeast
import androidx.annotation.RequiresApi
import at.bitfire.davdroid.db.AppDatabase
import at.bitfire.davdroid.db.WebDavDocument
import at.bitfire.davdroid.di.qualifier.IoDispatcher
import at.bitfire.davdroid.webdav.DavHttpClientBuilder
import at.bitfire.davdroid.webdav.HeadResponse
import at.bitfire.davdroid.webdav.RandomAccessCallbackWrapper
import com.google.errorprone.annotations.MustBeClosed
import io.ktor.http.ContentType
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.job
import kotlinx.coroutines.withContext
import java.util.logging.Level
import java.util.logging.Logger
import javax.inject.Inject

/**
 * Extracts a representative frame of a video, downloading only the required blocks of [PAGE_SIZE].
 */
class VideoThumbnailProvider @Inject constructor(
    private val davClientBuilder: DavHttpClientBuilder,
    private val db: AppDatabase,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
    private val logger: Logger,
    private val randomAccessCallbackWrapperFactory: RandomAccessCallbackWrapper.Factory
) : ThumbnailProvider {

    override val supportedFileExtensions: Set<String> =
        if (canScaleFrames) FILE_EXTENSIONS else emptySet()

    override val supportedMimeTypes: Set<ContentType> =
        if (canScaleFrames) MIME_TYPES else emptySet()

    override val requiresUnmeteredNetwork = true

    override suspend fun getThumbnail(doc: WebDavDocument, sizeHint: Point): ByteArray? {
        if (!canScaleFrames)
            return null

        // Cancelled together with the caller, so that blocked reads fail. Must not use the caller's thread, which may be blocked.
        val accessScope = CoroutineScope(SupervisorJob(currentCoroutineContext().job))
        return try {
            withContext(ioDispatcher) {
                openVideo(doc, accessScope)?.use { fd ->
                    extractFrame(fd, sizeHint)?.toJpeg()
                }
            }
        } catch (e: Exception) {
            // if cancelled, the retriever throws a RuntimeException; rethrow as CancellationException
            currentCoroutineContext().ensureActive()

            logger.log(Level.WARNING, "Couldn't create thumbnail of video ${doc.id}", e)
            null
        } finally {
            accessScope.cancel()
        }
    }

    /**
     * Opens a video for random access.
     *
     * @param doc           video to open
     * @param accessScope   scope for downloading blocks
     * @return file descriptor, or null if the server doesn't support random access
     */
    @MustBeClosed
    @RequiresApi(26)
    private suspend fun openVideo(doc: WebDavDocument, accessScope: CoroutineScope): ParcelFileDescriptor? {
        val url = doc.toKtorUrl(db)
        val httpClient = davClientBuilder.build(doc.mountId, logBody = false)

        var callback: RandomAccessCallbackWrapper? = null
        var fd: ParcelFileDescriptor? = null
        try {
            val headResponse = HeadResponse.fromUrl(httpClient, url)
            if (headResponse.supportsRandomAccess) {
                callback = randomAccessCallbackWrapperFactory.create(
                    httpClient = httpClient,
                    url = url,
                    mimeType = doc.mimeType,
                    headResponse = headResponse,
                    pageSize = PAGE_SIZE,
                    externalScope = accessScope
                )
                fd = callback.fileDescriptor()
            }
            return fd
        } finally {
            // the callback also closes the HTTP client
            if (fd == null)
                callback?.onRelease() ?: httpClient.close()
        }
    }

    /**
     * Extracts a representative frame. Blocks while the required data is downloaded.
     *
     * @param fd        video
     * @param sizeHint  maximum size of the frame (aspect ratio is kept)
     * @return upright frame, or null if there is none
     */
    @RequiresApi(27)
    private fun extractFrame(fd: ParcelFileDescriptor, sizeHint: Point): Bitmap? {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(fd.fileDescriptor)

            // 10 % of the duration to skip intros; -1 lets Android choose
            val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
            val timeUs = durationMs?.times(1000 / 10) ?: -1

            return retriever.getScaledFrameAtTime(
                timeUs,
                MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                sizeHint.x,
                sizeHint.y
            )
        } finally {
            retriever.release()     // close() requires API 29
        }
    }


    companion object {

        /** Big enough for the many scattered reads in MKV files, small enough to limit traffic. */
        const val PAGE_SIZE = 512 * 1024

        /** [MediaMetadataRetriever.getScaledFrameAtTime] exists since Android 8.1. */
        @ChecksSdkIntAtLeast(api = 27)
        private val canScaleFrames = Build.VERSION.SDK_INT >= 27

        // https://developer.android.com/media/platform/supported-formats; .mov is structured like .mp4
        private val FILE_EXTENSIONS = setOf(".mp4", ".m4v", ".mov", ".3gp", ".webm", ".mkv")
        private val MIME_TYPES = setOf(
            ContentType.Video.MP4,
            ContentType.parse("video/x-m4v"),
            ContentType.Video.QuickTime,
            ContentType.parse("video/3gpp"),
            ContentType.parse("video/webm"),
            ContentType.parse("video/x-matroska")
        )

    }

}
