/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.mapping.tasks.builder

import android.content.ContentValues
import android.content.Entity
import androidx.core.content.contentValuesOf
import at.bitfire.synctools.mapping.tasks.VToDoUtil
import at.bitfire.synctools.test.shouldMatch
import io.kotest.assertions.withClue
import io.kotest.matchers.nulls.shouldNotBeNull
import net.fortuna.ical4j.model.DateList
import net.fortuna.ical4j.model.property.DtStart
import net.fortuna.ical4j.model.property.ExDate
import net.fortuna.ical4j.model.property.RDate
import net.fortuna.ical4j.model.property.RRule
import org.dmfs.tasks.contract.TaskContract.Tasks
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.time.temporal.Temporal

@RunWith(RobolectricTestRunner::class)
class RecurrenceFieldsBuilderTest {

    private val builder = RecurrenceFieldsBuilder()


    @Test
    fun `No recurrence fields`() {
        val vtodo = VToDoUtil.build()
        val result = Entity(ContentValues())
        builder.build(from = vtodo, main = vtodo, to = result)
        result.entityValues shouldMatch contentValuesOf(
            Tasks.RRULE to null,
            Tasks.RDATE to null,
            Tasks.EXDATE to null
        )
    }

    @Test
    fun `RRULE is set`() {
        val vtodo = VToDoUtil.build(
            DtStart(LocalDate.of(2025, 1, 15)),
            RRule<Temporal>("FREQ=DAILY;COUNT=10")
        )
        val result = Entity(ContentValues())
        builder.build(from = vtodo, main = vtodo, to = result)
        result.entityValues shouldMatch contentValuesOf(
            Tasks.RRULE to "FREQ=DAILY;COUNT=10",
            Tasks.RDATE to null,
            Tasks.EXDATE to null
        )
    }

    @Test
    fun `RDATE all-day dates`() {
        val vtodo = VToDoUtil.build(
            DtStart(LocalDate.of(2025, 1, 10)),
            RDate(DateList(LocalDate.of(2025, 1, 15)))
        )
        val result = Entity(ContentValues())
        builder.build(from = vtodo, main = vtodo, to = result)
        val rdate = result.entityValues.getAsString(Tasks.RDATE)
        withClue("RDATE should be set") { rdate.shouldNotBeNull() }
    }

    @Test
    fun `EXDATE all-day dates`() {
        val vtodo = VToDoUtil.build(
            DtStart(LocalDate.of(2025, 1, 10)),
            RRule<Temporal>("FREQ=DAILY;COUNT=10"),
            ExDate(DateList(LocalDate.of(2025, 1, 15)))
        )
        val result = Entity(ContentValues())
        builder.build(from = vtodo, main = vtodo, to = result)
        val exdate = result.entityValues.getAsString(Tasks.EXDATE)
        withClue("EXDATE should be set") { exdate.shouldNotBeNull() }
    }

    @Test
    fun `RRULE with DATE-TIME DTSTART`() {
        val ts = ZonedDateTime.of(2025, 1, 15, 10, 0, 0, 0, ZoneOffset.UTC)
        val vtodo = VToDoUtil.build(
            DtStart(ts),
            RRule<Temporal>("FREQ=DAILY;COUNT=5")
        )
        val result = Entity(ContentValues())
        builder.build(from = vtodo, main = vtodo, to = result)
        result.entityValues shouldMatch contentValuesOf(
            Tasks.RRULE to "FREQ=DAILY;COUNT=5",
            Tasks.RDATE to null,
            Tasks.EXDATE to null
        )
    }

    @Test
    fun `Exception VToDo - recurrence fields are nulled out`() {
        val main = VToDoUtil.build(
            DtStart(LocalDate.of(2025, 1, 15)),
            RRule<Temporal>("FREQ=DAILY;COUNT=10")
        )
        val exception = VToDoUtil.build(
            DtStart(LocalDate.of(2025, 1, 17)),
            RRule<Temporal>("FREQ=DAILY;COUNT=5")
        )
        val result = Entity(ContentValues())
        builder.build(from = exception, main = main, to = result)
        result.entityValues shouldMatch contentValuesOf(
            Tasks.RRULE to null,
            Tasks.RDATE to null,
            Tasks.EXDATE to null
        )
    }

}
