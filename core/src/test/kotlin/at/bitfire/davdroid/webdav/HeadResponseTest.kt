/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.webdav

import io.kotest.matchers.shouldBe
import org.junit.Test
import java.time.Instant

class HeadResponseTest {

    private val complete = HeadResponse(
        size = 1,
        state = DocumentState(eTag = "etag", lastModified = Instant.EPOCH),
        supportsPartial = true
    )

    @Test
    fun `supportsRandomAccess is true with ETag only`() {
        val response = complete.copy(state = DocumentState(eTag = "etag"))

        val result = response.supportsRandomAccess

        result shouldBe true
    }

    @Test
    fun `supportsRandomAccess is true with Last-Modified only`() {
        val response = complete.copy(state = DocumentState(lastModified = Instant.EPOCH))

        val result = response.supportsRandomAccess

        result shouldBe true
    }

    @Test
    fun `supportsRandomAccess is false without size`() {
        val response = complete.copy(size = null)

        val result = response.supportsRandomAccess

        result shouldBe false
    }

    @Test
    fun `supportsRandomAccess is false without validator`() {
        val response = complete.copy(state = null)

        val result = response.supportsRandomAccess

        result shouldBe false
    }

    @Test
    fun `supportsRandomAccess is false when range support is unknown`() {
        val response = complete.copy(supportsPartial = null)

        val result = response.supportsRandomAccess

        result shouldBe false
    }

}
