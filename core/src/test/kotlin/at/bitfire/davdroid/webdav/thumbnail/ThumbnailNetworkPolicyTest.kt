/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.webdav.thumbnail

import io.kotest.matchers.shouldBe
import org.junit.Test

class ThumbnailNetworkPolicyTest {

    @Test
    fun `of returns DATA_SAVER_BLOCKED when metered with data saver`() {
        val status = ThumbnailNetworkPolicy.of(isMetered = true, dataSaverActive = true)

        status shouldBe ThumbnailNetworkPolicy.DATA_SAVER_BLOCKED
    }

    @Test
    fun `of returns METERED_REDUCED when metered without data saver`() {
        val status = ThumbnailNetworkPolicy.of(isMetered = true, dataSaverActive = false)

        status shouldBe ThumbnailNetworkPolicy.METERED_REDUCED
    }

    @Test
    fun `of returns UNRESTRICTED when unmetered without data saver`() {
        val status = ThumbnailNetworkPolicy.of(isMetered = false, dataSaverActive = false)

        status shouldBe ThumbnailNetworkPolicy.UNRESTRICTED
    }

    @Test
    fun `of returns UNRESTRICTED when unmetered with data saver`() {
        val status = ThumbnailNetworkPolicy.of(isMetered = false, dataSaverActive = true)

        status shouldBe ThumbnailNetworkPolicy.UNRESTRICTED
    }

}
