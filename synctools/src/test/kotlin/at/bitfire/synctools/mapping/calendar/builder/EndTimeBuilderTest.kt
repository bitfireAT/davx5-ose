/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.mapping.calendar.builder

import android.content.ContentValues
import android.content.Entity
import android.provider.CalendarContract.Events
import androidx.core.content.contentValuesOf
import at.bitfire.DefaultTimezoneRule
import at.bitfire.dateTimeValue
import at.bitfire.dateValue
import at.bitfire.synctools.icalendar.propertyListOf
import at.bitfire.synctools.test.shouldMatchIgnoringExtraFields
import at.bitfire.synctools.util.getTimeZoneOrThrow
import io.kotest.matchers.shouldBe
import net.fortuna.ical4j.model.TimeZoneRegistryFactory
import net.fortuna.ical4j.model.component.VEvent
import net.fortuna.ical4j.model.property.DtEnd
import net.fortuna.ical4j.model.property.DtStart
import net.fortuna.ical4j.model.property.Duration
import net.fortuna.ical4j.model.property.RRule
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.Period
import java.time.temporal.Temporal

@RunWith(RobolectricTestRunner::class)
class EndTimeBuilderTest {

    @get:Rule
    val tzRule = DefaultTimezoneRule("Europe/Berlin")

    private val tzRegistry = TimeZoneRegistryFactory.getInstance().createRegistry()
    private val tzVienna = tzRegistry.getTimeZoneOrThrow("Europe/Vienna")

    private val builder = EndTimeBuilder()

    @Test
    fun `Recurring event`() {
        val result = Entity(ContentValues())
        val event = VEvent(propertyListOf(
            DtStart(dateValue("20251010")),
            DtEnd(dateValue("20251011")),
            RRule<Temporal>("FREQ=DAILY;COUNT=5")
        ))

        builder.build(event, event, result)

        result.entityValues shouldMatchIgnoringExtraFields contentValuesOf(Events.DTEND to null)
    }


    @Test
    fun `Non-recurring all-day event (with DTEND)`() {
        val result = Entity(ContentValues())
        val event = VEvent(propertyListOf(
            DtStart(dateValue("20251010")),
            DtEnd(dateValue("20251011"))
        ))

        builder.build(event, event, result)

        result.entityValues shouldMatchIgnoringExtraFields contentValuesOf(
            Events.DTEND to 1760140800000,
            Events.EVENT_END_TIMEZONE to "UTC"
        )
    }

    @Test
    fun `Non-recurring all-day event (with DTEND before DTSTART)`() {
        val result = Entity(ContentValues())
        val event = VEvent(propertyListOf(
            DtStart(dateValue("20251010")),
            DtEnd(dateValue("20251001"))     // before DTSTART, should be ignored
        ))

        builder.build(event, event, result)

        // default duration: one day → 20251011
        result.entityValues shouldMatchIgnoringExtraFields contentValuesOf(
            Events.DTEND to 1760140800000,
            Events.EVENT_END_TIMEZONE to "UTC"
        )
    }

    @Test
    fun `Non-recurring all-day event (with DTEND equals DTSTART)`() {
        val result = Entity(ContentValues())
        val event = VEvent(propertyListOf(
            DtStart(dateValue("20251010")),
            DtEnd(dateValue("20251010"))     // equals DTSTART, should be ignored
        ))

        builder.build(event, event, result)

        // default duration: one day → 20251011
        result.entityValues shouldMatchIgnoringExtraFields contentValuesOf(
            Events.DTEND to 1760140800000,
            Events.EVENT_END_TIMEZONE to "UTC"
        )
    }

    @Test
    fun `Non-recurring non-all-day event (with floating DTEND)`() {
        val result = Entity(ContentValues())
        val event = VEvent(propertyListOf(
            DtStart(dateTimeValue("20251010T010203", tzVienna)),
            DtEnd(dateTimeValue("20251011T040506"))
        ))

        builder.build(event, event, result)

        result.entityValues shouldMatchIgnoringExtraFields contentValuesOf(
            Events.DTEND to 1760148306000L,
            Events.EVENT_END_TIMEZONE to tzRule.defaultZoneId.id
        )
    }

    @Test
    fun `Non-recurring non-all-day event (with UTC DTEND)`() {
        val result = Entity(ContentValues())
        val event = VEvent(propertyListOf(
            DtStart(dateTimeValue("20251010T010203", tzVienna)),
            DtEnd(dateTimeValue("20251011T040506Z"))
        ))

        builder.build(event, event, result)

        result.entityValues shouldMatchIgnoringExtraFields contentValuesOf(
            Events.DTEND to 1760155506000,
            Events.EVENT_END_TIMEZONE to "UTC"
        )
    }

    @Test
    fun `Non-recurring non-all-day event (with zoned DTEND)`() {
        val result = Entity(ContentValues())
        val event = VEvent(propertyListOf(
            DtStart(dateTimeValue("20251010T010203", tzVienna)),
            DtEnd(dateTimeValue("20251011T040506", tzVienna))
        ))

        builder.build(event, event, result)

        result.entityValues shouldMatchIgnoringExtraFields contentValuesOf(
            Events.DTEND to 1760148306000,
            Events.EVENT_END_TIMEZONE to "Europe/Vienna"
        )
    }

    @Test
    fun `Non-recurring non-all-day event (with zoned DTEND before DTSTART)`() {
        val result = Entity(ContentValues())
        val event = VEvent(propertyListOf(
            DtStart(dateTimeValue("20251011T040506", tzVienna)),
            DtEnd(dateTimeValue("20251010T040506", tzVienna))    // before DTSTART, should be ignored
        ))

        builder.build(event, event, result)

        // default duration: 0 sec -> DTEND == DTSTART in calendar provider
        result.entityValues shouldMatchIgnoringExtraFields contentValuesOf(
            Events.DTEND to 1760148306000,
            Events.EVENT_END_TIMEZONE to "Europe/Vienna"
        )
    }

    @Test
    fun `Non-recurring non-all-day event (with zoned DTEND equals DTSTART)`() {
        val result = Entity(ContentValues())
        val event = VEvent(propertyListOf(
            DtStart(dateTimeValue("20251011T040506", tzVienna)),
            DtEnd(dateTimeValue("20251011T040506", tzVienna))    // equals DTSTART, should be ignored
        ))

        builder.build(event, event, result)

        // default duration: 0 sec -> DTEND == DTSTART in calendar provider
        result.entityValues shouldMatchIgnoringExtraFields contentValuesOf(
            Events.DTEND to 1760148306000,
            Events.EVENT_END_TIMEZONE to "Europe/Vienna"
        )
    }

    @Test
    fun `Non-recurring all-day event (with DURATION)`() {
        val result = Entity(ContentValues())
        val event = VEvent(propertyListOf(
            DtStart(dateValue("20251010")),
            Duration(Period.ofDays(3))
        ))

        builder.build(event, event, result)

        result.entityValues shouldMatchIgnoringExtraFields contentValuesOf(
            Events.DTEND to 1760313600000,
            Events.EVENT_END_TIMEZONE to "UTC"
        )
    }

    @Test
    fun `Non-recurring all-day event (with negative DURATION)`() {
        val result = Entity(ContentValues())
        val event = VEvent(propertyListOf(
            DtStart(dateValue("20251010")),
            Duration(Period.ofDays(-3))     // invalid negative DURATION will be treated as positive
        ))

        builder.build(event, event, result)

        result.entityValues shouldMatchIgnoringExtraFields contentValuesOf(
            Events.DTEND to 1760313600000,
            Events.EVENT_END_TIMEZONE to "UTC"
        )
    }

    @Test
    fun `Non-recurring non-all-day event (with DURATION)`() {
        val result = Entity(ContentValues())
        val event = VEvent(propertyListOf(
            DtStart(dateTimeValue("20251010T010203", tzVienna)),
            Duration(java.time.Duration.ofMinutes(90))
        ))

        builder.build(event, event, result)

        result.entityValues shouldMatchIgnoringExtraFields contentValuesOf(
            Events.DTEND to 1760056323000,
            Events.EVENT_END_TIMEZONE to "Europe/Vienna"
        )
    }

    @Test
    fun `Non-recurring non-all-day event (with negative DURATION)`() {
        val result = Entity(ContentValues())
        val event = VEvent(propertyListOf(
            DtStart(dateTimeValue("20251010T010203", tzVienna)),
            Duration(java.time.Duration.ofMinutes(-90))     // invalid negative DURATION will be treated as positive
        ))

        builder.build(event, event, result)

        result.entityValues shouldMatchIgnoringExtraFields contentValuesOf(
            Events.DTEND to 1760056323000,
            Events.EVENT_END_TIMEZONE to "Europe/Vienna"
        )
    }

    @Test
    fun `Non-recurring all-day event (neither DTEND nor DURATION)`() {
        val result = Entity(ContentValues())
        val event = VEvent(propertyListOf(
            DtStart(dateValue("20251010"))
        ))

        builder.build(event, event, result)

        // default duration 1 day
        result.entityValues shouldMatchIgnoringExtraFields contentValuesOf(
            Events.DTEND to 1760140800000,
            Events.EVENT_END_TIMEZONE to "UTC"
        )
    }

    @Test
    fun `Non-recurring non-all-day event (neither DTEND nor DURATION)`() {
        val result = Entity(ContentValues())
        val event = VEvent(propertyListOf(
            DtStart(dateTimeValue("20251010T010203", tzVienna))
        ))

        builder.build(event, event, result)

        // default duration 0 seconds
        result.entityValues shouldMatchIgnoringExtraFields contentValuesOf(
            Events.DTEND to 1760050923000,
            Events.EVENT_END_TIMEZONE to "Europe/Vienna"
        )
    }


    @Test
    fun `alignWithDtStart(endDate=DATE, startDate=DATE)`() {
        val endDate = dateValue("20251007")
        val startDate = dateValue("20250101")

        val result = builder.alignWithDtStart(endDate, startDate)

        result shouldBe endDate
    }

    @Test
    fun `alignWithDtStart(endDate=DATE, startDate=DATE-TIME)`() {
        val endDate = dateValue("20251007")
        val startDate = dateTimeValue("20250101T005623", tzVienna)

        val result = builder.alignWithDtStart(endDate, startDate)

        result shouldBe dateTimeValue("20251007T005623", tzVienna)
    }

    @Test
    fun `alignWithDtStart(endDate=DATE, startDate=DATE-TIME (floating))`() {
        val endDate = dateValue("20251007")
        val startDate = dateTimeValue("20250101T005623")

        val result = builder.alignWithDtStart(endDate, startDate)

        result shouldBe dateTimeValue("20251007T005623", tzRule.defaultZoneId)
    }

    @Test
    fun `alignWithDtStart(endDate=DATE-TIME, startDate=DATE)`() {
        val endDate = dateTimeValue("20251007T010203Z")
        val startDate = dateValue("20250101")

        val result = builder.alignWithDtStart(endDate, startDate)

        result shouldBe dateValue("20251007")
    }

    @Test
    fun `alignWithDtStart(endDate=DATE-TIME, startDate=DATE-TIME)`() {
        val endDate = dateTimeValue("20251007T010203Z")
        val startDate = dateTimeValue("20250101T045623", tzVienna)

        val result = builder.alignWithDtStart(endDate, startDate)

        result shouldBe endDate
    }


    @Test
    fun `calculateFromDefault (DATE)`() {
        val startDate = dateValue("20251031")

        val result = builder.calculateFromDefault(startDate)

        result shouldBe dateValue("20251101")
    }

    @Test
    fun `calculateFromDefault (DATE-TIME)`() {
        val startDate = dateTimeValue("20251031T123456Z")

        val result = builder.calculateFromDefault(startDate)

        result shouldBe startDate
    }


    @Test
    fun `calculateFromDuration (startDate=DATE, duration is date-based)`() {
        val startDate = dateValue("20240228")
        val duration = java.time.Duration.ofDays(1)

        val result = builder.calculateFromDuration(startDate, duration)

        // leap day
        result shouldBe dateValue("20240229")
    }

    @Test
    fun `calculateFromDuration (startDate=DATE, duration is time-based)`() {
        val startDate = dateValue("20241231")
        val duration = java.time.Duration.ofHours(25)

        val result = builder.calculateFromDuration(startDate, duration)

        result shouldBe dateValue("20250101")
    }

    @Test
    fun `calculateFromDuration (startDate=DATE-TIME, duration is date-based)`() {
        val startDate = dateTimeValue("20250101T045623", tzVienna)
        val duration = java.time.Duration.ofDays(1)

        val result = builder.calculateFromDuration(startDate, duration)

        result shouldBe dateTimeValue("20250102T045623", tzVienna)
    }

    @Test
    fun `calculateFromDuration (startDate=DATE-TIME, duration is time-based)`() {
        val startDate = dateTimeValue("20250101T045623", tzVienna)
        val duration = java.time.Duration.ofHours(25)

        val result = builder.calculateFromDuration(startDate, duration)

        result shouldBe dateTimeValue("20250102T055623", tzVienna)
    }

    @Test
    fun `calculateFromDuration (startDate=DATE-TIME, duration is time-based and negative)`() {
        val startDate = dateTimeValue("20250101T045623", tzVienna)
        val duration = java.time.Duration.ofHours(-25)

        val result = builder.calculateFromDuration(startDate, duration)

        result shouldBe dateTimeValue("20250102T055623", tzVienna)
    }

}