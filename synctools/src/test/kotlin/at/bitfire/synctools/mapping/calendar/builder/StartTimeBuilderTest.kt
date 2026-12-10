/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.mapping.calendar.builder

import android.content.ContentValues
import android.content.Entity
import android.provider.CalendarContract.Events
import at.bitfire.DefaultTimezoneRule
import at.bitfire.dateTimeValue
import at.bitfire.dateValue
import at.bitfire.synctools.exception.InvalidICalendarException
import at.bitfire.synctools.icalendar.propertyListOf
import at.bitfire.synctools.util.getTimeZoneOrThrow
import io.kotest.assertions.assertSoftly
import io.kotest.assertions.throwables.shouldThrowWithMessage
import io.kotest.matchers.shouldBe
import net.fortuna.ical4j.model.ParameterList
import net.fortuna.ical4j.model.TimeZoneRegistryFactory
import net.fortuna.ical4j.model.component.VEvent
import net.fortuna.ical4j.model.parameter.TzId
import net.fortuna.ical4j.model.property.DtStart
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.temporal.Temporal

@RunWith(RobolectricTestRunner::class)
class StartTimeBuilderTest {

    @get:Rule
    val tzRule = DefaultTimezoneRule("Europe/Berlin")

    private val tzRegistry = TimeZoneRegistryFactory.getInstance().createRegistry()
    private val tzVienna = tzRegistry.getTimeZoneOrThrow("Europe/Vienna")

    private val builder = StartTimeBuilder()

    @Test
    fun `No start time`() {
        val result = Entity(ContentValues())
        val event = VEvent()

        shouldThrowWithMessage<InvalidICalendarException>("Missing DTSTART in VEVENT") {
            builder.build(event, event, result)
        }
    }

    @Test
    fun `All-day event`() {
        val result = Entity(ContentValues())
        val event = VEvent(propertyListOf(
            DtStart(dateValue("20251010"))
        ))

        builder.build(event, event, result)

        assertSoftly(result.entityValues) {
            get(Events.DTSTART) shouldBe 1760054400000
            get(Events.EVENT_TIMEZONE) shouldBe "UTC"
        }
    }

    @Test
    fun `Non-all-day event (floating DTSTART)`() {
        val result = Entity(ContentValues())
        val event = VEvent(propertyListOf(
            DtStart(dateTimeValue("20251010T010203"))
        ))

        builder.build(event, event, result)

        assertSoftly(result.entityValues) {
            get(Events.DTSTART) shouldBe 1760050923000L
            get(Events.EVENT_TIMEZONE) shouldBe tzRule.defaultZoneId.id
        }
    }

    @Test
    fun `Non-all-day event (UTC DTSTART)`() {
        val result = Entity(ContentValues())
        val event = VEvent(propertyListOf(
            DtStart(dateTimeValue("20251010T010203Z"))
        ))

        builder.build(event, event, result)

        assertSoftly(result.entityValues) {
            get(Events.DTSTART) shouldBe 1760058123000L
            get(Events.EVENT_TIMEZONE) shouldBe "UTC"
        }
    }

    @Test
    fun `Non-all-day event (zoned DTSTART)`() {
        val result = Entity(ContentValues())
        val event = VEvent(propertyListOf(
            DtStart(dateTimeValue("20251010T010203", tzVienna))
        ))

        builder.build(event, event, result)

        assertSoftly(result.entityValues) {
            get(Events.DTSTART) shouldBe 1760050923000
            get(Events.EVENT_TIMEZONE) shouldBe "Europe/Vienna"
        }
    }

    @Test
    fun `Unknown timezone uses default timezone`() {
        // ical4j 4.3.0: unknown TZID is treated as floating under relaxed validation, so the
        // default timezone is used — same result as a floating DTSTART.
        val result = Entity(ContentValues())
        val event = VEvent(propertyListOf(
            DtStart<Temporal>(ParameterList(listOf(TzId("Etc/ABC"))), "20251010T010203")
        ))

        builder.build(event, event, result)

        assertSoftly(result.entityValues) {
            get(Events.DTSTART) shouldBe 1760050923000L
            get(Events.EVENT_TIMEZONE) shouldBe tzRule.defaultZoneId.id
        }
    }

}