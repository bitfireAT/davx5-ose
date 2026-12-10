/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.mapping.jtx.handler

import android.content.ContentValues
import android.content.Entity
import androidx.core.content.contentValuesOf
import at.bitfire.dateTimeValue
import at.bitfire.dateValue
import at.bitfire.synctools.exception.InvalidLocalResourceException
import at.bitfire.synctools.icalendar.dtEnd
import at.bitfire.synctools.icalendar.dtStart
import at.bitfire.synctools.icalendar.due
import at.bitfire.synctools.icalendar.plusAssign
import at.bitfire.synctools.mapping.jtx.builder.TimeFieldsBuilder
import at.bitfire.synctools.util.getTimeZoneOrThrow
import at.techbee.jtx.JtxContract
import io.kotest.assertions.assertSoftly
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import net.fortuna.ical4j.model.Property
import net.fortuna.ical4j.model.TimeZoneRegistryFactory
import net.fortuna.ical4j.model.component.CalendarComponent
import net.fortuna.ical4j.model.component.VJournal
import net.fortuna.ical4j.model.component.VToDo
import net.fortuna.ical4j.model.property.DtEnd
import net.fortuna.ical4j.model.property.DtStart
import net.fortuna.ical4j.model.property.Due
import net.fortuna.ical4j.model.property.Duration
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.Instant
import java.time.temporal.Temporal
import kotlin.jvm.optionals.getOrNull

@RunWith(RobolectricTestRunner::class)
class TimeFieldsHandlerTest {

    private val tzRegistry = TimeZoneRegistryFactory.getInstance().createRegistry()
    private val tzVienna = tzRegistry.getTimeZoneOrThrow("Europe/Vienna")

    private val builder = TimeFieldsBuilder()
    private val handler = TimeFieldsHandler()

    private fun <T: CalendarComponent> buildAndProcess(original: T, result: T): T {
        val entity = Entity(ContentValues())
        builder.build(from = original, main = original, to = entity)
        handler.process(from = entity, main = entity, to = result)
        return result
    }

    private fun buildAndProcess(original: VToDo): VToDo = buildAndProcess(original, VToDo())

    @Test
    fun `No time fields`() {
        val result = buildAndProcess(VToDo())

        assertSoftly(result) {
            dtStart<Temporal>().shouldBeNull()
            dtEnd<Temporal>().shouldBeNull()
            due<Temporal>().shouldBeNull()
            getProperty<Duration>(Property.DURATION).getOrNull().shouldBeNull()
        }
    }

    @Test
    fun `DTSTART UTC round-trip`() {
        val original = VToDo().apply {
            this += DtStart(dateTimeValue("20260518T120000Z"))
        }

        val result = buildAndProcess(original)

        assertSoftly(result) {
            dtStart<Temporal>() shouldBe original.dtStart<Temporal>()
            due<Temporal>().shouldBeNull()
        }
    }

    @Test
    fun `DTSTART with timezone round-trip`() {
        val original = VToDo().apply {
            this += DtStart(dateTimeValue("20260518T120000", tzVienna))
        }

        val result = buildAndProcess(original)

        result.dtStart<Temporal>() shouldBe original.dtStart<Temporal>()
    }

    @Test
    fun `DTSTART floating round-trip`() {
        val original = VToDo().apply {
            this += DtStart(dateTimeValue("20260518T120000"))
        }

        val result = buildAndProcess(original)

        result.dtStart<Temporal>() shouldBe original.dtStart<Temporal>()
    }

    @Test
    fun `DTSTART all-day round-trip`() {
        val original = VToDo().apply {
            this += DtStart(dateValue("20260518"))
        }

        val result = buildAndProcess(original)

        result.dtStart<Temporal>() shouldBe original.dtStart<Temporal>()
    }

    @Test
    fun `DTSTART and DUE with timezone round-trip`() {
        val original = VToDo().apply {
            this += DtStart(dateTimeValue("20260518T120000", tzVienna))
            this += Due(dateTimeValue("20260520T120000", tzVienna))
        }

        val result = buildAndProcess(original)

        assertSoftly(result) {
            dtStart<Temporal>() shouldBe original.dtStart<Temporal>()
            due<Temporal>() shouldBe original.due<Temporal>()
        }
    }

    @Test
    fun `DTSTART with timezone UTC string is treated as UTC`() {
        val epochMillis = 1779105600000L  // 2026-05-18T12:00:00Z
        val input = Entity(
            contentValuesOf(
                JtxContract.JtxICalObject.DTSTART to epochMillis,
                JtxContract.JtxICalObject.DTSTART_TIMEZONE to "UTC"
            )
        )
        val output = VToDo()

        handler.process(from = input, main = input, to = output)

        output.dtStart<Temporal>() shouldBe DtStart(Instant.ofEpochMilli(epochMillis))
    }

    @Test
    fun `DTSTART with invalid timezone falls back to UTC`() {
        val epochMillis = 1779105600000L  // 2026-05-18T12:00:00Z
        val input = Entity(
            contentValuesOf(
                JtxContract.JtxICalObject.DTSTART to epochMillis,
                JtxContract.JtxICalObject.DTSTART_TIMEZONE to "Invalid/Timezone"
            )
        )
        val output = VToDo()

        handler.process(from = input, main = input, to = output)

        // Invalid timezone must be ignored and interpreted as UTC
        output.dtStart<Temporal>() shouldBe DtStart(Instant.ofEpochMilli(epochMillis))
    }

    @Test
    fun `DTSTART and DURATION round-trip`() {
        val original = VToDo().apply {
            this += DtStart(dateTimeValue("20260518T120000", tzVienna))
            this += Duration("P1D")
        }

        val result = buildAndProcess(original)

        assertSoftly(result) {
            dtStart<Temporal>() shouldBe original.dtStart<Temporal>()
            getProperty<Duration>(Property.DURATION).getOrNull()?.value shouldBe original.getProperty<Duration>(Property.DURATION).getOrNull()?.value
        }
    }

    @Test
    fun `DURATION without DTSTART throws InvalidLocalResourceException`() {
        val input = Entity(
            contentValuesOf(
                JtxContract.JtxICalObject.DURATION to "P1D"
            )
        )
        shouldThrow<InvalidLocalResourceException> {
            handler.process(from = input, main = input, to = VToDo())
        }
    }

    @Test
    fun `DURATION is ignored when DUE is set`() {
        val original = VToDo().apply {
            this += DtStart(dateTimeValue("20260518T120000", tzVienna))
            this += Duration("P1D")
            this += Due(dateTimeValue("20260519T120000", tzVienna))
        }
        val result = buildAndProcess(original)

        assertSoftly(result) {
            due<Temporal>().shouldNotBeNull()
            duration.shouldBeNull()
        }
    }

    @Test
    fun `DTEND and DUE are ignored for VJOURNAL`() {
        val original = VJournal().apply {
            this += DtStart(dateTimeValue("20260518T120000", tzVienna))
            this += DtEnd(dateTimeValue("20260519T120000", tzVienna))
            this += Due(dateTimeValue("20260519T120000", tzVienna))
        }
        val result = buildAndProcess(original, result = VJournal())

        assertSoftly(result) {
            dtStart<Temporal>().shouldNotBeNull()
            dtEnd<Temporal>().shouldBeNull()
            due<Temporal>().shouldBeNull()
        }
    }

    @Test
    fun `DURATION ignored for VJOURNAL`() {
        val original = VJournal().apply {
            this += DtStart(dateTimeValue("20260518T120000", tzVienna))
            this += Duration("P1D")
        }
        val result = buildAndProcess(original, result = VJournal())

        assertSoftly(result) {
            dtStart<Temporal>().shouldNotBeNull()
            duration.shouldBeNull()
        }
    }
}
