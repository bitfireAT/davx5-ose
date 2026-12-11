/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.icalendar

import android.content.Entity
import android.provider.CalendarContract.Events
import androidx.core.content.contentValuesOf
import io.kotest.assertions.withClue
import io.kotest.matchers.string.shouldContain
import at.bitfire.synctools.mapping.calendar.handler.StartTimeHandler
import net.fortuna.ical4j.model.component.VEvent
import net.fortuna.ical4j.model.property.DtStamp
import net.fortuna.ical4j.model.property.Uid
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.StringWriter
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Regression test for https://github.com/bitfireAT/davx5-ose/issues/3125 and
 * https://github.com/bitfireAT/davx5/issues/1021: with ical4j 4.4.0, events in zones without
 * active DST rules (Europe/Moscow, Asia/Karachi, Australia/Darwin, …) were uploaded with
 * a wrong offset (TZOFFSETFROM instead of TZOFFSETTO was used), so DTSTART was 1 hour off.
 */
@RunWith(RobolectricTestRunner::class)
class TimeZoneOffsetUploadRegressionTest {

    private fun generate(tzId: String, localStart: LocalDateTime): String {
        val millis = localStart.atZone(ZoneId.of(tzId)).toInstant().toEpochMilli()
        val entity = Entity(contentValuesOf(
            Events.DTSTART to millis,
            Events.EVENT_TIMEZONE to tzId
        ))

        val vEvent = VEvent()
        StartTimeHandler().process(entity, entity, vEvent)
        vEvent += Uid("regression-test")
        vEvent += DtStamp("20261210T000000Z")

        val writer = StringWriter()
        ICalendarGenerator().write(AssociatedEvents(main = vEvent, exceptions = emptyList(), prodId = null), writer)
        return writer.toString()
    }

    private fun assertWallClockPreserved(tzId: String, local: String) {
        val expected = "DTSTART;TZID=$tzId:" + local.replace("-", "").replace(":", "")
        val ics = generate(tzId, LocalDateTime.parse(local))
        withClue("Generated iCalendar:\n$ics") {
            ics shouldContain expected
        }
    }

    @Test
    fun `Europe-Moscow (offset from last transition, no DST)`() =
        assertWallClockPreserved("Europe/Moscow", "2026-12-10T05:00:00")

    @Test
    fun `Asia-Karachi (offset from last transition, no DST)`() =
        assertWallClockPreserved("Asia/Karachi", "2026-12-10T05:00:00")

    @Test
    fun `Australia-Darwin (offset from last transition, no DST)`() =
        assertWallClockPreserved("Australia/Darwin", "2026-12-10T05:00:00")

    @Test
    fun `Europe-Moscow in summer`() =
        assertWallClockPreserved("Europe/Moscow", "2026-07-10T05:00:00")
}
