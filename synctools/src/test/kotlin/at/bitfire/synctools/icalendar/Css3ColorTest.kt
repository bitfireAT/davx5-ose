/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.icalendar

import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class Css3ColorTest {

    @Test
    fun `colorFromString() with color names and RGB values`() {
        // color name
        Css3Color.colorFromString("yellow") shouldBe 0xffffff00.toInt()

        // RGB value
        Css3Color.colorFromString("#ffff00") shouldBe 0xffffff00.toInt()

        // ARGB value
        Css3Color.colorFromString("#ffffff00") shouldBe 0xffffff00.toInt()

        // empty value
        Css3Color.colorFromString("").shouldBeNull()

        // invalid value
        Css3Color.colorFromString("DoesNotExist").shouldBeNull()
    }

    @Test
    fun `fromString() is case-insensitive`() {
        // lower case
        Css3Color.fromString("yellow")?.argb shouldBe 0xffffff00.toInt()

        // capitalized
        Css3Color.fromString("Yellow")?.argb shouldBe 0xffffff00.toInt()

        // not-existing color
        Css3Color.fromString("DoesNotExist").shouldBeNull()
    }

    @Test
    fun `nearestMatch() of every color is the color itself`() {
        // every color is its own nearest match
        Css3Color.entries.forEach {
            Css3Color.nearestMatch(it.argb).argb shouldBe it.argb
        }
    }

}
