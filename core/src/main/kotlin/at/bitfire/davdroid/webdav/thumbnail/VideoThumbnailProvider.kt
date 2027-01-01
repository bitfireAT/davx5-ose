/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.webdav.thumbnail

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Point
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.ktor.KtorDataSource
import androidx.media3.effect.Presentation
import androidx.media3.exoplayer.SeekParameters
import androidx.media3.exoplayer.source.ForwardingMediaSourceFactory
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy
import androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy
import androidx.media3.inspector.frame.FrameExtractor
import at.bitfire.davdroid.db.AppDatabase
import at.bitfire.davdroid.db.WebDavDocument
import at.bitfire.davdroid.webdav.DavHttpClientBuilder
import at.bitfire.davdroid.webdav.HeadResponse
import dagger.hilt.android.qualifiers.ApplicationContext
import io.ktor.client.HttpClient
import io.ktor.http.ContentType
import io.ktor.http.Headers
import io.ktor.http.Url
import io.ktor.util.toMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.guava.await
import kotlinx.coroutines.job
import kotlinx.coroutines.withContext
import java.util.logging.Level
import java.util.logging.Logger
import javax.annotation.WillNotClose
import javax.inject.Inject

/** Extracts a frame of a video with Media3, downloading only the required parts. */
@OptIn(UnstableApi::class)
class VideoThumbnailProvider @Inject constructor(
    @ApplicationContext private val context: Context,
    private val davClientBuilder: DavHttpClientBuilder,
    private val db: AppDatabase,
    private val logger: Logger
) : ThumbnailProvider {

    override val supportedFileExtensions: Set<String> = FORMATS.map { it.extension }.toSet()

    override val supportedMimeTypes: Set<ContentType> = FORMATS.flatMap { it.mimeTypes }.toSet()

    override val requiresUnmeteredNetwork = true

    override suspend fun getThumbnail(doc: WebDavDocument, sizeHint: Point): ByteArray? {
        val url = doc.toKtorUrl(db)
        return davClientBuilder.build(doc.mountId, logBody = false).use { httpClient ->
            try {
                val headers = doc.toDocumentState()?.conditionalHeaders() ?: Headers.Empty
                // without random access, Media3 would download everything before the requested position
                if (HeadResponse.fromUrl(httpClient, url).supportsRandomAccess)
                    extractFrame(httpClient, url, headers, sizeHint).toJpeg()
                else
                    null
            } catch (e: Exception) {
                currentCoroutineContext().ensureActive()

                logger.log(Level.WARNING, "Couldn't create thumbnail of video ${doc.id}", e)
                null
            }
        }
    }

    /**
     * Extracts the keyframe closest to [POSITION_MS], or the first frame if that fails.
     *
     * @param httpClient    client for downloading the video
     * @param url           video URL
     * @param headers       additional request headers
     * @param sizeHint      preferred size; only the height is used (aspect ratio is kept)
     * @return upright frame
     */
    private suspend fun extractFrame(
        @WillNotClose httpClient: HttpClient,
        url: Url,
        headers: Headers,
        sizeHint: Point
    ): Bitmap {
        val mediaSourceFactory = mediaSourceFactory(httpClient, headers, currentCoroutineContext().job)

        // must always be the same thread; only queues the work, which Media3 does on its own threads
        return withContext(Dispatchers.Main) {
            FrameExtractor.Builder(context, MediaItem.fromUri(url.toString()))
                .setEffects(listOf(Presentation.createForHeight(sizeHint.y)))
                .setMediaSourceFactory(mediaSourceFactory)
                .setSeekParameters(SeekParameters.CLOSEST_SYNC)
                .build().use { extractor ->
                    val frame = try {
                        extractor.getFrame(POSITION_MS).await()
                    } catch (_: Exception) {
                        ensureActive()
                        extractor.getFrame(0).await()   // for instance if the video is only partly uploaded
                    }
                    frame.bitmap
                }
        }
    }

    /**
     * @param httpClient    client for downloading the video
     * @param headers       additional request headers
     * @param job           when it isn't active anymore, reading the video fails
     * @return factory for media sources that read the video over HTTP
     */
    private fun mediaSourceFactory(
        @WillNotClose httpClient: HttpClient,
        headers: Headers,
        job: Job
    ): MediaSource.Factory {
        val dataSourceFactory = KtorDataSource.Factory(httpClient)
            .setDefaultRequestProperties(headers.toMap().mapValues { (_, values) -> values.first() })
        val httpFactory = ProgressiveMediaSource.Factory { BufferedDataSource(dataSourceFactory.createDataSource()) }
            .setLoadErrorHandlingPolicy(FailFastPolicy)

        return object : ForwardingMediaSourceFactory(httpFactory) {
            override fun createMediaSource(mediaItem: MediaItem): MediaSource =
                CancellableMediaSource(super.createMediaSource(mediaItem), job)
        }
    }


    /** Doesn't repeat failed requests. */
    private object FailFastPolicy : DefaultLoadErrorHandlingPolicy() {
        override fun getRetryDelayMsFor(loadErrorInfo: LoadErrorHandlingPolicy.LoadErrorInfo) = C.TIME_UNSET
    }

    companion object {

        /** Late enough to skip studio logos. For shorter videos, Media3 uses the last keyframe. */
        private const val POSITION_MS = 2 * 60 * 1000L

        private data class Format(
            val extension: String,
            val mimeTypes: Set<ContentType>
        )

        private val FORMATS = listOf(
            Format(".mp4", setOf(ContentType.Video.MP4)),
            Format(".m4v", setOf(ContentType.parse("video/x-m4v"))),
            Format(".mov", setOf(ContentType.Video.QuickTime)),
            Format(".3gp", setOf(ContentType.parse("video/3gpp"))),
            Format(".mkv", setOf(ContentType.parse("video/x-matroska"), ContentType.parse("video/matroska"))),
            Format(".webm", setOf(ContentType.parse("video/webm")))
        )

    }

}
