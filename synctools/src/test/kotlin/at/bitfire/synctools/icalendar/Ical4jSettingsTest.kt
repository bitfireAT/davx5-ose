/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.icalendar

import io.kotest.matchers.shouldBe
import net.fortuna.ical4j.util.TimeZones
import org.junit.Test

class Ical4jSettingsTest {

    @Test
    fun `DATE values are in UTC`() {
        /* ical4j can treat DATE values either as
           - floating (= system time zone), or
           - UTC.

           This is controlled by the "net.fortuna.ical4j.timezone.date.floating" setting.

           The Calendar provider requires date timestamps to be in UTC, so we will test that.
        */
        TimeZones.getDateTimeZone() shouldBe TimeZones.getUtcTimeZone()
    }

}
