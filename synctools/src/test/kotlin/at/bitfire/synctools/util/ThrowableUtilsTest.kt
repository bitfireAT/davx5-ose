/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.util

import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import org.junit.Test

class ThrowableUtilsTest {

    @Test
    fun `causedBy() matches the receiver itself`() {
        val exception = IllegalStateException("boom")

        val result = exception.causedBy<IllegalStateException>()

        result shouldBe exception
    }

    @Test
    fun `causedBy() matches one level down`() {
        val cause = IllegalStateException("boom")
        val exception = RuntimeException("wrapper", cause)

        val result = exception.causedBy<IllegalStateException>()

        result shouldBe cause
    }

    @Test
    fun `causedBy() matches several levels down`() {
        val cause = IllegalStateException("boom")
        val exception = RuntimeException("outer", RuntimeException("inner", cause))

        val result = exception.causedBy<IllegalStateException>()

        result shouldBe cause
    }

    @Test
    fun `causedBy() returns null when nothing matches`() {
        val exception = RuntimeException("outer", RuntimeException("inner"))

        val result = exception.causedBy<IllegalStateException>()

        result.shouldBeNull()
    }

}
