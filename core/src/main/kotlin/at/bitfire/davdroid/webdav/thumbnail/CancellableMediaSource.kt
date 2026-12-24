/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.webdav.thumbnail

import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.source.MediaPeriod
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.SampleStream
import androidx.media3.exoplayer.source.WrappingMediaSource
import androidx.media3.exoplayer.trackselection.ExoTrackSelection
import androidx.media3.exoplayer.upstream.Allocator
import kotlinx.coroutines.Job
import java.io.IOException

/**
 * Makes the player fail as soon as a job isn't active anymore.
 *
 * Media3 extracts frames of one video after another, so a video that never delivers a frame would block all others.
 *
 * @param source    media source to wrap
 * @param job       job that needs the media source
 */
@OptIn(UnstableApi::class)
internal class CancellableMediaSource(
    source: MediaSource,
    private val job: Job
) : WrappingMediaSource(source) {

    override fun prepareSourceInternal() = prepareChildSource()

    override fun createPeriod(id: MediaSource.MediaPeriodId, allocator: Allocator, startPositionUs: Long): MediaPeriod =
        CancellablePeriod(mediaSource.createPeriod(id, allocator, startPositionUs))

    override fun releasePeriod(mediaPeriod: MediaPeriod) =
        mediaSource.releasePeriod((mediaPeriod as CancellablePeriod).original)

    private fun throwIfCancelled() {
        if (!job.isActive)
            throw IOException("Cancelled")
    }


    private inner class CancellablePeriod(val original: MediaPeriod) : MediaPeriod by original {

        override fun prepare(callback: MediaPeriod.Callback, positionUs: Long) {
            // the player only knows this period, not the original one
            original.prepare(object : MediaPeriod.Callback {
                override fun onPrepared(mediaPeriod: MediaPeriod) =
                    callback.onPrepared(this@CancellablePeriod)

                override fun onContinueLoadingRequested(source: MediaPeriod) =
                    callback.onContinueLoadingRequested(this@CancellablePeriod)
            }, positionUs)
        }

        override fun maybeThrowPrepareError() {
            throwIfCancelled()
            original.maybeThrowPrepareError()
        }

        override fun selectTracks(
            selections: Array<out ExoTrackSelection?>,
            mayRetainStreamFlags: BooleanArray,
            streams: Array<SampleStream?>,
            streamResetFlags: BooleanArray,
            positionUs: Long
        ): Long {
            // otherwise, the player waits forever without calling any method that checks for cancellation
            check(selections.any { it != null }) { "No playable video track" }

            return original.selectTracks(selections, mayRetainStreamFlags, streams, streamResetFlags, positionUs)
        }

        /** Called regularly after preparation, even if the player only waits for the decoded frame. */
        override fun discardBuffer(positionUs: Long, toKeyframe: Boolean) {
            throwIfCancelled()
            original.discardBuffer(positionUs, toKeyframe)
        }

    }

}
