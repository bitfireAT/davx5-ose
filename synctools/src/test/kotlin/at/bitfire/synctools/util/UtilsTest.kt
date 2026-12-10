/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.util

import at.bitfire.synctools.util.Utils.containsIgnoreCase
import io.kotest.matchers.shouldBe
import org.junit.Test

class UtilsTest {

    @Test
    fun `containsIgnoreCase with exact case match`() {
        setOf("TRIGGER").containsIgnoreCase("TRIGGER") shouldBe true
    }

    @Test
    fun `containsIgnoreCase with lowercase value`() {
        setOf("TRIGGER").containsIgnoreCase("trigger") shouldBe true
    }

    @Test
    fun `containsIgnoreCase with mixed-case value`() {
        setOf("TRIGGER").containsIgnoreCase("Trigger") shouldBe true
    }

    @Test
    fun `containsIgnoreCase with no match`() {
        setOf("TRIGGER").containsIgnoreCase("ACTION") shouldBe false
    }

    @Test
    fun `containsIgnoreCase with empty set`() {
        emptySet<String>().containsIgnoreCase("TRIGGER") shouldBe false
    }

}
