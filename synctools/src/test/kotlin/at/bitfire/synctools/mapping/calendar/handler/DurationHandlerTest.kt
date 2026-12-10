/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.mapping.calendar.handler

import android.content.Entity
import android.provider.CalendarContract.Events
import androidx.core.content.contentValuesOf
import at.bitfire.synctools.icalendar.dtEnd
import io.kotest.assertions.assertSoftly
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import net.fortuna.ical4j.model.component.VEvent
import net.fortuna.ical4j.model.property.DtEnd
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.temporal.Temporal

@RunWith(RobolectricTestRunner::class)
class DurationHandlerTest {

    private val tzVienna = ZoneId.of("Europe/Vienna")

    private val handler = DurationHandler()

    // Note: When the calendar provider sets a non-null DURATION, it implies that the event is recurring.

    @Test
    fun `All-day event with all-day duration`() {
        val result = VEvent()
        val entity = Entity(contentValuesOf(
            Events.ALL_DAY to 1,
            Events.DTSTART to 1592733600000L,   // 21/06/2020 10:00 UTC
            Events.DURATION to "P4D"
        ))
        handler.process(entity, entity, result)
        assertSoftly(result) {
            dtEnd<LocalDate>() shouldBe DtEnd(LocalDate.of(2020, 6, 25))
            duration.shouldBeNull()
        }
    }

    @Test
    fun `All-day event with negative all-day duration`() {
        val result = VEvent()
        val entity = Entity(contentValuesOf(
            Events.ALL_DAY to 1,
            Events.DTSTART to 1592733600000L,   // 21/06/2020 10:00 UTC
            Events.DURATION to "P-4D"
        ))
        handler.process(entity, entity, result)
        assertSoftly(result) {
            dtEnd<LocalDate>() shouldBe DtEnd(LocalDate.of(2020, 6, 25))
            duration.shouldBeNull()
        }
    }

    @Test
    fun `All-day event with non-all-day duration`() {
        val result = VEvent()
        val entity = Entity(contentValuesOf(
            Events.ALL_DAY to 1,
            Events.DTSTART to 1760486400000L,   // Wed Oct 15 2025 00:00:00 GMT+0000
            Events.DURATION to "PT24H"
        ))
        handler.process(entity, entity, result)
        assertSoftly(result) {
            dtEnd<LocalDate>() shouldBe DtEnd(LocalDate.of(2025, 10, 16))
            duration.shouldBeNull()
        }
    }

    @Test
    fun `All-day event with negative non-all-day duration`() {
        val result = VEvent()
        val entity = Entity(contentValuesOf(
            Events.ALL_DAY to 1,
            Events.DTSTART to 1760486400000L,   // Wed Oct 15 2025 00:00:00 GMT+0000
            Events.DURATION to "PT-24H"
        ))
        handler.process(entity, entity, result)
        assertSoftly(result) {
            dtEnd<LocalDate>() shouldBe DtEnd(LocalDate.of(2025, 10, 16))
            duration.shouldBeNull()
        }
    }

    @Test
    fun `Non-all-day event with all-day duration`() {
        val result = VEvent()
        val entity = Entity(contentValuesOf(
            Events.ALL_DAY to 0,
            Events.DTSTART to 1761433200000L,  // Sun Oct 26 2025 01:00:00 GMT+0200
            Events.EVENT_TIMEZONE to "Europe/Vienna",
            Events.DURATION to "P1D",
        ))
        // DST transition at 03:00, clock is set back to 02:00 → P1D = PT25H
        handler.process(entity, entity, result)
        val viennaDateTime = ZonedDateTime.of(2025, 10, 27, 1, 0, 0, 0, tzVienna)
        assertSoftly(result) {
            dtEnd<ZonedDateTime>() shouldBe DtEnd(viennaDateTime)
            duration.shouldBeNull()
        }
    }

    @Test
    fun `Non-all-day event with negative all-day duration`() {
        val result = VEvent()
        val entity = Entity(contentValuesOf(
            Events.ALL_DAY to 0,
            Events.DTSTART to 1761433200000L,  // Sun Oct 26 2025 01:00:00 GMT+0200
            Events.EVENT_TIMEZONE to "Europe/Vienna",
            Events.DURATION to "P-1D",
        ))
        // DST transition at 03:00, clock is set back to 02:00 → P1D = PT25H
        handler.process(entity, entity, result)
        val viennaDateTime = ZonedDateTime.of(2025, 10, 27, 1, 0, 0, 0, tzVienna)
        assertSoftly(result) {
            dtEnd<ZonedDateTime>() shouldBe DtEnd(viennaDateTime)
            duration.shouldBeNull()
        }
    }

    @Test
    fun `Non-all-day event with non-all-day duration`() {
        val result = VEvent()
        val entity = Entity(contentValuesOf(
            Events.ALL_DAY to 0,
            Events.DTSTART to 1761433200000L,  // Sun Oct 26 2025 01:00:00 GMT+0200
            Events.EVENT_TIMEZONE to "Europe/Vienna",
            Events.DURATION to "PT24H"
        ))
        // DST transition at 03:00, clock is set back to 02:00 → PT24H goes one hour back
        handler.process(entity, entity, result)
        val viennaDateTime = ZonedDateTime.of(2025, 10, 27, 0, 0, 0, 0, tzVienna)
        assertSoftly(result) {
            dtEnd<ZonedDateTime>() shouldBe DtEnd(viennaDateTime)
            duration.shouldBeNull()
        }
    }

    @Test
    fun `Non-all-day event with negative non-all-day duration`() {
        val result = VEvent()
        val entity = Entity(contentValuesOf(
            Events.ALL_DAY to 0,
            Events.DTSTART to 1761433200000L,  // Sun Oct 26 2025 01:00:00 GMT+0200
            Events.EVENT_TIMEZONE to "Europe/Vienna",
            Events.DURATION to "PT-24H"     // will be converted to PT24H
        ))
        // DST transition at 03:00, clock is set back to 02:00 → PT24H goes one hour back
        handler.process(entity, entity, result)
        val viennaDateTime = ZonedDateTime.of(2025, 10, 27, 0, 0, 0, 0, tzVienna)
        assertSoftly(result) {
            dtEnd<ZonedDateTime>() shouldBe DtEnd(viennaDateTime)
            duration.shouldBeNull()
        }
    }

    @Test
    fun `Non-all-day event with UTC time zone`() {
        val result = VEvent()
        val entity = Entity(contentValuesOf(
            Events.ALL_DAY to 0,
            Events.DTSTART to 1761433200000L,
            Events.EVENT_TIMEZONE to "UTC",
            Events.DURATION to "PT1H"
        ))

        handler.process(entity, entity, result)

        assertSoftly(result) {
            dtEnd<Instant>() shouldBe DtEnd(Instant.ofEpochMilli(1761433200000L) + Duration.ofHours(1))
            duration.shouldBeNull()
        }
    }


    // skip conditions

    @Test
    fun `Skip if DTSTART is not set`() {
        val result = VEvent()
        val entity = Entity(contentValuesOf(
            Events.DURATION to "PT1H"
        ))
        handler.process(entity, entity, result)
        result.duration.shouldBeNull()
    }

    @Test
    fun `Skip if DTEND and DURATION are set`() {
        val result = VEvent()
        val entity = Entity(contentValuesOf(
            Events.DTSTART to 1761433200000L,
            Events.DTEND to 1761433200000L,
            Events.DURATION to "P1D"
        ))
        handler.process(entity, entity, result)
        result.duration.shouldBeNull()
    }

    @Test
    fun `Skip if DURATION is not set`() {
        val result = VEvent()
        val entity = Entity(contentValuesOf(
            Events.DTSTART to 1761433200000L,  // Sun Oct 26 2025 01:00:00 GMT+0200
            Events.EVENT_TIMEZONE to "Europe/Vienna"
        ))
        handler.process(entity, entity, result)
        assertSoftly(result) {
            dtEnd<Temporal>().shouldBeNull()
            duration.shouldBeNull()
        }
    }

}