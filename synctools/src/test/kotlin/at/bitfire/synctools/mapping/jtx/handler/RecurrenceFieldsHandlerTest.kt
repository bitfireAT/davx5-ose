/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.mapping.jtx.handler

import android.content.ContentValues
import android.content.Entity
import androidx.core.content.contentValuesOf
import at.bitfire.dateTimeValue
import at.bitfire.synctools.util.AndroidTimeUtils.toTimestamp
import at.techbee.jtx.JtxContract
import io.kotest.assertions.assertSoftly
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldBeSingle
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import net.fortuna.ical4j.model.ParameterList
import net.fortuna.ical4j.model.Property
import net.fortuna.ical4j.model.component.VToDo
import net.fortuna.ical4j.model.parameter.TzId
import net.fortuna.ical4j.model.parameter.Value
import net.fortuna.ical4j.model.property.ExDate
import net.fortuna.ical4j.model.property.RDate
import net.fortuna.ical4j.model.property.RRule
import net.fortuna.ical4j.model.property.RecurrenceId
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.ZoneOffset
import java.time.temporal.Temporal
import kotlin.jvm.optionals.getOrNull

@RunWith(RobolectricTestRunner::class)
class RecurrenceFieldsHandlerTest {

    private val handler = RecurrenceFieldsHandler()

    @Test
    fun `No recurrence fields leaves task empty`() {
        val input = Entity(ContentValues())
        val output = VToDo()

        handler.process(from = input, main = input, to = output)

        assertSoftly(output) {
            rRule.shouldBeNull()
            rDates.shouldBeEmpty()
            exDates.shouldBeEmpty()
            recurrenceId.shouldBeNull()
        }
    }

    @Test
    fun `RRULE without DTSTART is parsed without alignment`() {
        val input = Entity(contentValuesOf(JtxContract.JtxICalObject.RRULE to "FREQ=DAILY;COUNT=10"))
        val output = VToDo()

        handler.process(from = input, main = input, to = output)

        output.rRule shouldBe RRule<Temporal>("FREQ=DAILY;COUNT=10")
    }

    @Test
    fun `RRULE with COUNT is parsed correctly`() {
        val input = Entity(
            contentValuesOf(
                JtxContract.JtxICalObject.DTSTART to timestamp("20251002T111413Z"),
                JtxContract.JtxICalObject.DTSTART_TIMEZONE to "UTC",
                JtxContract.JtxICalObject.RRULE to "FREQ=WEEKLY;COUNT=5"
            )
        )
        val output = VToDo()

        handler.process(from = input, main = input, to = output)

        output.rRule shouldBe RRule<Temporal>("FREQ=WEEKLY;COUNT=5")
    }

    @Test
    fun `RRULE with UNTIL before DTSTART is skipped`() {
        val input = Entity(
            contentValuesOf(
                JtxContract.JtxICalObject.DTSTART to timestamp("20251002T111413Z"),
                JtxContract.JtxICalObject.DTSTART_TIMEZONE to "UTC",
                JtxContract.JtxICalObject.RRULE to "FREQ=DAILY;UNTIL=20251002T111300Z"
            )
        )
        val output = VToDo()

        handler.process(from = input, main = input, to = output)

        output.rRule.shouldBeNull()
    }

    @Test
    fun `RRULE with DATE UNTIL aligned to UTC DATE-TIME when DTSTART is DATE-TIME`() {
        val input = Entity(
            contentValuesOf(
                JtxContract.JtxICalObject.DTSTART to timestamp("20251002T111413Z"),
                JtxContract.JtxICalObject.DTSTART_TIMEZONE to "UTC",
                JtxContract.JtxICalObject.RRULE to "FREQ=DAILY;UNTIL=20251015"
            )
        )
        val output = VToDo()

        handler.process(from = input, main = input, to = output)

        output.rRule!!.value shouldBe "FREQ=DAILY;UNTIL=20251015T111413Z"
    }

    @Test
    fun `RRULE with DATE-TIME UNTIL aligned to DATE when DTSTART is all-day`() {
        val input = Entity(
            contentValuesOf(
                JtxContract.JtxICalObject.DTSTART to timestamp("20251002T000000Z"),
                JtxContract.JtxICalObject.DTSTART_TIMEZONE to JtxContract.JtxICalObject.TZ_ALLDAY,
                JtxContract.JtxICalObject.RRULE to "FREQ=DAILY;UNTIL=20251015T153118Z"
            )
        )
        val output = VToDo()

        handler.process(from = input, main = input, to = output)

        output.rRule!!.value shouldBe "FREQ=DAILY;UNTIL=20251015"
    }

    @Test
    fun `RRULE with invalid DTSTART timezone falls back to UTC`() {
        val input = Entity(
            contentValuesOf(
                JtxContract.JtxICalObject.DTSTART to timestamp("20251002T111413Z"),
                JtxContract.JtxICalObject.DTSTART_TIMEZONE to "Invalid/Timezone",
                JtxContract.JtxICalObject.RRULE to "FREQ=DAILY;UNTIL=20251015"
            )
        )
        val output = VToDo()

        handler.process(from = input, main = input, to = output)

        output.rRule!!.value shouldBe "FREQ=DAILY;UNTIL=20251015T111413Z"
    }

    @Test
    fun `RDATE is parsed into rDates`() {
        val input = Entity(
            contentValuesOf(
                JtxContract.JtxICalObject.DTSTART_TIMEZONE to "UTC",
                JtxContract.JtxICalObject.RDATE to timestamp("20260522T120000Z")
            )
        )
        val output = VToDo()

        handler.process(from = input, main = input, to = output)

        output.rDates.shouldBeSingle() shouldBe RDate<Temporal>(ParameterList(), "20260522T120000Z")
    }

    @Test
    fun `RDATE all-day has VALUE=DATE`() {
        val input = Entity(
            contentValuesOf(
                JtxContract.JtxICalObject.DTSTART_TIMEZONE to JtxContract.JtxICalObject.TZ_ALLDAY,
                JtxContract.JtxICalObject.RDATE to timestamp("20260522T120000Z")
            )
        )
        val output = VToDo()

        handler.process(from = input, main = input, to = output)

        output.rDates.shouldBeSingle() shouldBe RDate<Temporal>(ParameterList(listOf(Value.DATE)), "20260522")
    }

    @Test
    fun `EXDATE all-day has VALUE=DATE`() {
        val input = Entity(
            contentValuesOf(
                JtxContract.JtxICalObject.DTSTART_TIMEZONE to JtxContract.JtxICalObject.TZ_ALLDAY,
                JtxContract.JtxICalObject.RRULE to "FREQ=DAILY;COUNT=5",
                JtxContract.JtxICalObject.EXDATE to timestamp("20260522T120000Z")
            )
        )
        val output = VToDo()

        handler.process(from = input, main = input, to = output)

        output.exDates.shouldBeSingle() shouldBe ExDate<Temporal>(ParameterList(listOf(Value.DATE)), "20260522")
    }

    @Test
    fun `EXDATE without RRULE or RDATE is ignored`() {
        val input = Entity(
            contentValuesOf(
                JtxContract.JtxICalObject.DTSTART_TIMEZONE to "UTC",
                JtxContract.JtxICalObject.EXDATE to timestamp("20260522T120000Z")
            )
        )
        val output = VToDo()

        handler.process(from = input, main = input, to = output)

        output.exDates.shouldBeEmpty()
    }

    @Test
    fun `Invalid RRULE is ignored without crash`() {
        val input = Entity(contentValuesOf(JtxContract.JtxICalObject.RRULE to "NOT_A_VALID_RRULE"))
        val output = VToDo()

        handler.process(from = input, main = input, to = output)

        output.rRule.shouldBeNull()
    }

    @Test
    fun `Invalid RDATE is ignored without crash`() {
        val input = Entity(contentValuesOf(JtxContract.JtxICalObject.RDATE to "NOT_A_VALID_RDATE"))
        val output = VToDo()

        handler.process(from = input, main = input, to = output)

        output.rDates.shouldBeEmpty()
    }

    @Test
    fun `RDATE invalid timestamp entries are ignored`() {
        val input = Entity(
            contentValuesOf(
                JtxContract.JtxICalObject.DTSTART_TIMEZONE to "UTC",
                JtxContract.JtxICalObject.RDATE to "invalid,${timestamp("20260522T120000Z")}"
            )
        )
        val output = VToDo()

        handler.process(from = input, main = input, to = output)

        output.rDates.shouldBeSingle() shouldBe RDate<Temporal>(ParameterList(), "20260522T120000Z")
    }

    @Test
    fun `Invalid EXDATE is ignored without crash`() {
        val input = Entity(
            contentValuesOf(
                JtxContract.JtxICalObject.RRULE to "FREQ=DAILY;COUNT=5",
                JtxContract.JtxICalObject.EXDATE to "NOT_A_VALID_EXDATE"
            )
        )
        val output = VToDo()

        handler.process(from = input, main = input, to = output)

        assertSoftly(output) {
            rRule shouldBe RRule<Temporal>("FREQ=DAILY;COUNT=5")
            exDates.shouldBeEmpty()
        }
    }

    @Test
    fun `RDATE with named DTSTART timezone uses timezone`() {
        val input = Entity(
            contentValuesOf(
                JtxContract.JtxICalObject.DTSTART_TIMEZONE to "Europe/Vienna",
                JtxContract.JtxICalObject.RDATE to timestamp("20260522T120000Z")
            )
        )
        val output = VToDo()

        handler.process(from = input, main = input, to = output)

        output.rDates.shouldBeSingle() shouldBe RDate<Temporal>(ParameterList(listOf(TzId("Europe/Vienna"))), "20260522T140000")
    }

    @Test
    fun `RDATE with invalid DTSTART timezone falls back to UTC`() {
        val input = Entity(
            contentValuesOf(
                JtxContract.JtxICalObject.DTSTART_TIMEZONE to "Invalid/Timezone",
                JtxContract.JtxICalObject.RDATE to timestamp("20260522T120000Z")
            )
        )
        val output = VToDo()

        handler.process(from = input, main = input, to = output)

        output.rDates.shouldBeSingle() shouldBe RDate<Temporal>(ParameterList(), "20260522T120000Z")
    }

    @Test
    fun `EXDATE with named DTSTART timezone uses timezone`() {
        val input = Entity(
            contentValuesOf(
                JtxContract.JtxICalObject.DTSTART_TIMEZONE to "Europe/Vienna",
                JtxContract.JtxICalObject.RRULE to "FREQ=DAILY;COUNT=5",
                JtxContract.JtxICalObject.EXDATE to timestamp("20260522T120000Z")
            )
        )
        val output = VToDo()

        handler.process(from = input, main = input, to = output)

        output.exDates.shouldBeSingle() shouldBe ExDate<Temporal>(ParameterList(listOf(TzId("Europe/Vienna"))), "20260522T140000")
    }

    @Test
    fun `EXDATE with invalid DTSTART timezone falls back to UTC`() {
        val input = Entity(
            contentValuesOf(
                JtxContract.JtxICalObject.DTSTART_TIMEZONE to "Invalid/Timezone",
                JtxContract.JtxICalObject.RRULE to "FREQ=DAILY;COUNT=5",
                JtxContract.JtxICalObject.EXDATE to timestamp("20260522T120000Z")
            )
        )
        val output = VToDo()

        handler.process(from = input, main = input, to = output)

        output.exDates.shouldBeSingle() shouldBe ExDate<Temporal>(ParameterList(), "20260522T120000Z")
    }

    @Test
    fun `Exception does not map RRULE RDATE or EXDATE`() {
        val input = Entity(
            contentValuesOf(
                JtxContract.JtxICalObject.RECURID to "20260516T120000Z",
                JtxContract.JtxICalObject.RECURID_TIMEZONE to "UTC",
                JtxContract.JtxICalObject.RRULE to "FREQ=DAILY;COUNT=5",
                JtxContract.JtxICalObject.RDATE to timestamp("20260522T120000Z"),
                JtxContract.JtxICalObject.EXDATE to timestamp("20260522T120000Z")
            )
        )
        val main = Entity(ContentValues())
        val output = VToDo()

        handler.process(from = input, main = main, to = output)

        assertSoftly(output) {
            rRule.shouldBeNull()
            rDates.shouldBeEmpty()
            exDates.shouldBeEmpty()
            recurrenceId shouldBe RecurrenceId<Temporal>(ParameterList(), "20260516T120000Z")
        }
    }

    @Test
    fun `RECURRENCE-ID with UTC timezone is mapped`() {
        val input = Entity(
            contentValuesOf(
                JtxContract.JtxICalObject.RECURID to "20260516T120000Z",
                JtxContract.JtxICalObject.RECURID_TIMEZONE to "UTC"
            )
        )
        val main = Entity(ContentValues())
        val output = VToDo()

        handler.process(from = input, main = main, to = output)

        output.recurrenceId shouldBe RecurrenceId<Temporal>(ParameterList(), "20260516T120000Z")
    }

    @Test
    fun `RECURRENCE-ID with UTC offset timezone is mapped without TZID`() {
        val input = Entity(
            contentValuesOf(
                JtxContract.JtxICalObject.RECURID to "20260516T120000Z",
                JtxContract.JtxICalObject.RECURID_TIMEZONE to ZoneOffset.UTC.id
            )
        )
        val main = Entity(ContentValues())
        val output = VToDo()

        handler.process(from = input, main = main, to = output)

        output.recurrenceId shouldBe RecurrenceId<Temporal>(ParameterList(), "20260516T120000Z")
    }

    @Test
    fun `RECURRENCE-ID with named timezone is mapped`() {
        val input = Entity(
            contentValuesOf(
                JtxContract.JtxICalObject.RECURID to "20260516T120000",
                JtxContract.JtxICalObject.RECURID_TIMEZONE to "Europe/Vienna"
            )
        )
        val main = Entity(ContentValues())
        val output = VToDo()

        handler.process(from = input, main = main, to = output)

        output.recurrenceId shouldBe RecurrenceId<Temporal>(ParameterList(listOf(TzId("Europe/Vienna"))), "20260516T120000")
    }

    @Test
    fun `RECURRENCE-ID with floating time is mapped`() {
        val input = Entity(contentValuesOf(JtxContract.JtxICalObject.RECURID to "20260516T120000"))
        val main = Entity(ContentValues())
        val output = VToDo()

        handler.process(from = input, main = main, to = output)

        output.recurrenceId shouldBe RecurrenceId<Temporal>(ParameterList(), "20260516T120000")
    }

    @Test
    fun `RECURRENCE-ID with all-day timezone is mapped with VALUE DATE`() {
        val input = Entity(
            contentValuesOf(
                JtxContract.JtxICalObject.RECURID to "20260523",
                JtxContract.JtxICalObject.RECURID_TIMEZONE to JtxContract.JtxICalObject.TZ_ALLDAY
            )
        )
        val main = Entity(ContentValues())
        val output = VToDo()

        handler.process(from = input, main = main, to = output)

        output.recurrenceId shouldBe RecurrenceId<Temporal>(ParameterList(listOf(Value.DATE)), "20260523")
    }

    @Test
    fun `Exception without RECURRENCE-ID is ignored`() {
        val input = Entity(ContentValues())
        val main = Entity(ContentValues())
        val output = VToDo()

        handler.process(from = input, main = main, to = output)

        output.recurrenceId.shouldBeNull()
    }
}

private val VToDo.rRule: RRule<*>?
    get() = getProperty<RRule<*>>(Property.RRULE).getOrNull()

private val VToDo.rDates: List<RDate<Temporal>>
    get() = getProperties(Property.RDATE)

private val VToDo.exDates: List<ExDate<Temporal>>
    get() = getProperties(Property.EXDATE)

private val VToDo.recurrenceId: RecurrenceId<*>?
    get() = getProperty<RecurrenceId<*>>(Property.RECURRENCE_ID).getOrNull()

private fun timestamp(value: String): String =
    dateTimeValue(value).toTimestamp().toString()
