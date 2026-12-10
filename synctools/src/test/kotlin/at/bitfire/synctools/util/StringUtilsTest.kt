/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.util

import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import org.junit.Test

class StringUtilsTest {

    @Test
    fun `trimToNull() with empty string returns null`() {
        "".trimToNull().shouldBeNull()
    }

    @Test
    fun `trimToNull() without whitespace returns string`() {
        "test".trimToNull() shouldBe "test"
    }

    @Test
    fun `trimToNull() with null returns null`() {
        null.trimToNull().shouldBeNull()
    }

    @Test
    fun `trimToNull() with surrounding whitespace returns trimmed string`() {
        "\r\n  test  ".trimToNull() shouldBe "test"
    }

}