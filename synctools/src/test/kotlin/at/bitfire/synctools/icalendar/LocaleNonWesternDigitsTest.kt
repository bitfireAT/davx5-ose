/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.icalendar

import io.kotest.matchers.shouldBe
import net.fortuna.ical4j.model.property.TzOffsetFrom
import org.junit.AfterClass
import org.junit.Assume
import org.junit.BeforeClass
import org.junit.Test
import java.time.ZoneOffset
import java.util.Locale

class LocaleNonWesternDigitsTest {

    companion object {
        val origLocale = Locale.getDefault()
        val testLocale = Locale("fa", "ir", "u-un-arabext")

        @BeforeClass
        @JvmStatic
        fun setFaIrArabLocale() {
            Assume.assumeTrue("Persian (Iran) locale not available", testLocale.language == "fa")
            Locale.setDefault(testLocale)
        }

        @AfterClass
        @JvmStatic
        fun resetLocale() {
            Locale.setDefault(origLocale)
        }

    }

    @Test
    fun `String format() with Persian locale uses Persian digits`() {
        // does not fail if the Locale with Persian digits is available
        String.format("%d", 2020) shouldBe "۲۰۲۰"
    }

    @Test
    fun `String format() with root locale uses Western digits`() {
        String.format(Locale.ROOT, "%d", 2020) shouldBe "2020"
    }

    @Test()
    fun `ical4j with Persian locale uses Western digits`() {
        val offset = TzOffsetFrom(ZoneOffset.ofHours(1))
        val iCal = offset.toString()
        iCal shouldBe "TZOFFSETFROM:+0100\r\n"        // fails: is "TZOFFSETFROM:+۰۱۰۰\r\n" instead
    }

}
