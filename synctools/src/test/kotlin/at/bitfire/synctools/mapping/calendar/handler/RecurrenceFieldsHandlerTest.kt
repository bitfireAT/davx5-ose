/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.mapping.calendar.handler

import android.content.ContentValues
import android.content.Entity
import android.provider.CalendarContract.Events
import androidx.core.content.contentValuesOf
import at.bitfire.dateValue
import io.kotest.assertions.assertSoftly
import io.kotest.matchers.collections.shouldBeSingle
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.optional.shouldBePresent
import io.kotest.matchers.shouldBe
import net.fortuna.ical4j.model.DateList
import net.fortuna.ical4j.model.Parameter
import net.fortuna.ical4j.model.ParameterList
import net.fortuna.ical4j.model.Property
import net.fortuna.ical4j.model.component.VEvent
import net.fortuna.ical4j.model.parameter.Value
import net.fortuna.ical4j.model.property.ExDate
import net.fortuna.ical4j.model.property.ExRule
import net.fortuna.ical4j.model.property.RDate
import net.fortuna.ical4j.model.property.RRule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDate
import java.time.temporal.Temporal
import kotlin.jvm.optionals.getOrNull

@RunWith(RobolectricTestRunner::class)
class RecurrenceFieldsHandlerTest {

    private val handler = RecurrenceFieldsHandler()

    @Test
    fun `Recurring exception`() {
        val result = VEvent()
        val entity = Entity(
            contentValuesOf(
                Events.DTSTART to System.currentTimeMillis(),
                Events.RRULE to "FREQ=DAILY;COUNT=10",
                Events.RDATE to "20251010T010203Z",
                Events.EXRULE to "FREQ=WEEKLY;COUNT=1",
                Events.EXDATE to "20260201T010203Z"
            )
        )

        handler.process(entity, Entity(ContentValues()), result)

        // exceptions must never have recurrence properties
        assertSoftly(result) {
            getProperty<RRule<*>>(Property.RRULE).getOrNull().shouldBeNull()
            getProperty<RDate<*>>(Property.RDATE).getOrNull().shouldBeNull()
            getProperty<ExRule<*>>(Property.EXRULE).getOrNull().shouldBeNull()
            getProperty<ExDate<*>>(Property.EXDATE).getOrNull().shouldBeNull()
        }
    }

    @Test
    fun `Non-recurring main event`() {
        val result = VEvent()
        val entity = Entity(
            contentValuesOf(
                Events.DTSTART to System.currentTimeMillis(),
                Events.EXRULE to "FREQ=WEEKLY;COUNT=1",
                Events.EXDATE to "20260201T010203Z"
            )
        )

        handler.process(entity, entity, result)

        // non-recurring events must never have recurrence properties
        assertSoftly(result) {
            getProperty<RRule<*>>(Property.RRULE).getOrNull().shouldBeNull()
            getProperty<RDate<*>>(Property.RDATE).getOrNull().shouldBeNull()
            getProperty<ExRule<*>>(Property.EXRULE).getOrNull().shouldBeNull()
            getProperty<ExDate<*>>(Property.EXDATE).getOrNull().shouldBeNull()
        }
    }

    @Test
    fun `Recurring main event`() {
        val result = VEvent()
        val entity = Entity(
            contentValuesOf(
                Events.DTSTART to 1759403653000,    // Thu Oct 02 2025 11:14:13 GMT+0000
                Events.EVENT_TIMEZONE to "UTC",
                Events.RRULE to "FREQ=DAILY;COUNT=10",      // Oct 02 ... Oct 12
                Events.RDATE to "20251002T111413Z,20251015T010203Z",    // RDATE at event start as required by Android plus Oct 15
                Events.EXRULE to "FREQ=WEEKLY;COUNT=1",     // meaningless EXRULE/EXDATE
                Events.EXDATE to "20260201T010203Z"
            )
        )

        handler.process(entity, entity, result)

        assertSoftly(result) {
            getProperties<RRule<Temporal>>(Property.RRULE) shouldBe listOf(RRule<Temporal>("FREQ=DAILY;COUNT=10"))
            getProperties<RDate<Temporal>>(Property.RDATE) shouldBe listOf(RDate<Temporal>(ParameterList(), "20251015T010203Z"))
            getProperties<ExRule<Temporal>>(Property.EXRULE).joinToString { it.value } shouldBe "FREQ=WEEKLY;COUNT=1"
            getProperties<ExDate<Temporal>>(Property.EXDATE).joinToString { it.value } shouldBe "20260201T010203Z"
        }
    }

    @Test
    fun `Recurring main event (all-day)`() {
        val result = VEvent()
        val entity = Entity(
            contentValuesOf(
                Events.ALL_DAY to 1,
                Events.DTSTART to 1759363200000,    // Thu Oct 02 2025 00:00:00 GMT+0000
                Events.RRULE to "FREQ=DAILY;COUNT=10",      // Oct 02 ... Oct 12
                Events.RDATE to "20251002,20251015",        // RDATE at event start as required by Android plus Oct 15
                Events.EXRULE to "FREQ=WEEKLY;COUNT=1",     // meaningless EXRULE/EXDATE
                Events.EXDATE to "20260201T010203Z"
            )
        )

        handler.process(entity, entity, result)

        assertSoftly(result) {
            getProperties<RRule<Temporal>>(Property.RRULE) shouldBe listOf(RRule<Temporal>("FREQ=DAILY;COUNT=10"))
            getProperties<RDate<LocalDate>>(Property.RDATE) shouldBe
                listOf(RDate(ParameterList(listOf(Value.DATE)), DateList(listOf(dateValue("20251015")))))
            getProperties<ExRule<Temporal>>(Property.EXRULE).joinToString { it.value } shouldBe "FREQ=WEEKLY;COUNT=1"
            assertSoftly(getProperties<ExDate<Temporal>>(Property.EXDATE).shouldBeSingle()) {
                value shouldBe "20260201"
                // all-day EXDATE must have VALUE=DATE
                getParameter<Value>(Parameter.VALUE).shouldBePresent() shouldBe Value.DATE
            }
        }
    }

    @Test
    fun `RRULE with UNTIL before DTSTART`() {
        val result = VEvent()
        val entity = Entity(
            contentValuesOf(
                Events.DTSTART to 1759403653000,    // Thu Oct 02 2025 11:14:13 GMT+0000
                Events.RRULE to "FREQ=DAILY;UNTIL=20251002T111300Z",
                Events.EXDATE to "1759403653000"            // should be removed because the only RRULE is invalid and discarded,
                // so the whole event isn't recurring anymore
            )
        )

        handler.process(entity, entity, result)

        assertSoftly(result) {
            getProperty<RRule<*>>(Property.RRULE).getOrNull().shouldBeNull()
            getProperty<ExDate<*>>(Property.EXDATE).getOrNull().shouldBeNull()
        }
    }

    @Test
    fun `EXRULE with UNTIL before DTSTART`() {
        val result = VEvent()
        val entity = Entity(
            contentValuesOf(
                Events.DTSTART to 1759403653000,    // Thu Oct 02 2025 11:14:13 GMT+0000,
                Events.RRULE to "FREQ=DAILY;COUNT=10",      // EXRULE is only processed for recurring events
                Events.EXRULE to "FREQ=DAILY;UNTIL=20251002T111300Z"
            )
        )

        handler.process(entity, entity, result)

        result.getProperty<ExRule<*>>(Property.EXRULE).getOrNull().shouldBeNull()
    }

    @Test
    fun `EXDATE with explicit UTC timezone`() {
        val result = VEvent()
        val entity = Entity(
            contentValuesOf(
                Events.DTSTART to 1759403653000,    // Thu Oct 02 2025 11:14:13 GMT+0000,
                Events.RRULE to "FREQ=DAILY;COUNT=10",
                Events.EXDATE to "UTC;20251003T111413"
            )
        )

        handler.process(entity, entity, result)

        result.getRequiredProperty<ExDate<*>>(Property.EXDATE) shouldBe ExDate<Temporal>("20251003T111413Z")
    }

}
