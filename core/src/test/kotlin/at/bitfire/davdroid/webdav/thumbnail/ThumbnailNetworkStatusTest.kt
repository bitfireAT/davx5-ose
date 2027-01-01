/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.webdav.thumbnail

import io.kotest.matchers.shouldBe
import org.junit.Test

class ThumbnailNetworkStatusTest {

    @Test
    fun `of returns DATA_SAVER_BLOCKED when metered with data saver`() {
        val status = ThumbnailNetworkStatus.of(isMetered = true, dataSaverEnabled = true)

        status shouldBe ThumbnailNetworkStatus.DATA_SAVER_BLOCKED
    }

    @Test
    fun `of returns METERED_REDUCED when metered without data saver`() {
        val status = ThumbnailNetworkStatus.of(isMetered = true, dataSaverEnabled = false)

        status shouldBe ThumbnailNetworkStatus.METERED_REDUCED
    }

    @Test
    fun `of returns UNRESTRICTED when unmetered without data saver`() {
        val status = ThumbnailNetworkStatus.of(isMetered = false, dataSaverEnabled = false)

        status shouldBe ThumbnailNetworkStatus.UNRESTRICTED
    }

    @Test
    fun `of returns UNRESTRICTED when unmetered with data saver`() {
        val status = ThumbnailNetworkStatus.of(isMetered = false, dataSaverEnabled = true)

        status shouldBe ThumbnailNetworkStatus.UNRESTRICTED
    }

}
