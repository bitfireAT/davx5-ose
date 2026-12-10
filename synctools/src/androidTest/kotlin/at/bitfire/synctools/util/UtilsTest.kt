/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.util

import at.bitfire.synctools.util.Utils.capitalize
import at.bitfire.synctools.util.trimToNull
import io.kotest.matchers.shouldBe
import org.junit.Test

class UtilsTest {

    @Test
    fun testCapitalize() {
        "utils test".capitalize() shouldBe "Utils Test" // Test multiple words
        "utils".capitalize() shouldBe "Utils" // Test single word
        "".capitalize() shouldBe "" // Test empty string
    }

}