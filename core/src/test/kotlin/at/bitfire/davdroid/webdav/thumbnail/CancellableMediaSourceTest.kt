/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.webdav.thumbnail

import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.source.MediaPeriod
import androidx.media3.exoplayer.source.MediaSource
import io.kotest.assertions.throwables.shouldThrow
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.Job
import org.junit.Test
import java.io.IOException

@OptIn(UnstableApi::class)
class CancellableMediaSourceTest {

    private val job = Job()

    private val originalPeriod = mockk<MediaPeriod>(relaxed = true)
    private val source = CancellableMediaSource(
        mockk(relaxed = true) {
            every { createPeriod(any(), any(), any()) } returns originalPeriod
        },
        job
    )


    @Test
    fun `prepare() reports the wrapped period`() {
        val callback = mockk<MediaPeriod.Callback>(relaxed = true)
        every { originalPeriod.prepare(any(), any()) } answers {
            firstArg<MediaPeriod.Callback>().onPrepared(originalPeriod)
        }
        val period = createPeriod()

        period.prepare(callback, 0)

        verify { callback.onPrepared(period) }
    }

    @Test
    fun `maybeThrowPrepareError() of period only throws when cancelled`() {
        val period = createPeriod()
        period.maybeThrowPrepareError()

        job.cancel()

        shouldThrow<IOException> { period.maybeThrowPrepareError() }
        verify(exactly = 1) { originalPeriod.maybeThrowPrepareError() }
    }

    /** Otherwise, the player would wait forever without checking for cancellation. */
    @Test
    fun `selectTracks() fails without playable video track`() {
        val period = createPeriod()

        shouldThrow<IllegalStateException> {
            period.selectTracks(arrayOf(null), booleanArrayOf(false), arrayOf(null), booleanArrayOf(false), 0)
        }
    }

    @Test
    fun `discardBuffer() only throws when cancelled`() {
        val period = createPeriod()
        period.discardBuffer(0, false)

        job.cancel()

        shouldThrow<IOException> { period.discardBuffer(0, false) }
        verify(exactly = 1) { originalPeriod.discardBuffer(0, false) }
    }


    // helpers

    private fun createPeriod(): MediaPeriod =
        source.createPeriod(MediaSource.MediaPeriodId(Any()), mockk(), 0)

}
