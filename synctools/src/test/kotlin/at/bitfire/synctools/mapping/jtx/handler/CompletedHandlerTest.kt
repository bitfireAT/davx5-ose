/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.mapping.jtx.handler

import android.content.ContentValues
import android.content.Entity
import androidx.core.content.contentValuesOf
import at.bitfire.synctools.mapping.jtx.JtxProperty
import at.techbee.jtx.JtxContract
import io.kotest.assertions.assertSoftly
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import net.fortuna.ical4j.model.Property
import net.fortuna.ical4j.model.component.VJournal
import net.fortuna.ical4j.model.component.VToDo
import net.fortuna.ical4j.model.property.Completed
import net.fortuna.ical4j.model.property.XProperty
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.Instant
import kotlin.jvm.optionals.getOrNull

@RunWith(RobolectricTestRunner::class)
class CompletedHandlerTest {

    private val handler = CompletedHandler()

    @Test
    fun `No COMPLETED`() {
        val input = Entity(ContentValues())
        val output = VToDo()

        handler.process(from = input, main = input, to = output)

        output.getProperty<Completed>(Property.COMPLETED).getOrNull().shouldBeNull()
    }

    @Test
    fun `COMPLETED with value`() {
        val completed = 1_700_000_000_000L
        val input = Entity(contentValuesOf(JtxContract.JtxICalObject.COMPLETED to completed))
        val output = VToDo()

        handler.process(from = input, main = input, to = output)

        output.getProperty<Completed>(Property.COMPLETED).getOrNull() shouldBe Completed(Instant.ofEpochMilli(completed))
    }

    @Test
    fun `COMPLETED with invalid value`() {
        val input = Entity(contentValuesOf(JtxContract.JtxICalObject.COMPLETED to "a"))
        val output = VToDo()

        handler.process(from = input, main = input, to = output)

        output.getProperty<Completed>(Property.COMPLETED).getOrNull().shouldBeNull()
    }

    @Test
    fun `COMPLETED without COMPLETED_TIMEZONE has no X-COMPLETEDTIMEZONE`() {
        val completed = 1_700_000_000_000L
        val input = Entity(contentValuesOf(JtxContract.JtxICalObject.COMPLETED to completed))
        val output = VToDo()

        handler.process(from = input, main = input, to = output)

        assertSoftly(output) {
            getProperty<Completed>(Property.COMPLETED).getOrNull() shouldBe Completed(Instant.ofEpochMilli(completed))
            getProperty<XProperty>(JtxProperty.X_COMPLETEDTIMEZONE).getOrNull().shouldBeNull()
        }
    }

    @Test
    fun `COMPLETED with COMPLETED_TIMEZONE adds X-COMPLETEDTIMEZONE`() {
        val completed = 1_700_000_000_000L
        val input = Entity(
            contentValuesOf(
                JtxContract.JtxICalObject.COMPLETED to completed,
                JtxContract.JtxICalObject.COMPLETED_TIMEZONE to "Europe/Vienna"
            )
        )
        val output = VToDo()

        handler.process(from = input, main = input, to = output)

        assertSoftly(output) {
            getProperty<Completed>(Property.COMPLETED).getOrNull() shouldBe Completed(Instant.ofEpochMilli(completed))
            getProperty<XProperty>(JtxProperty.X_COMPLETEDTIMEZONE).getOrNull()?.value shouldBe "Europe/Vienna"
        }
    }

    @Test
    fun `COMPLETED with UTC COMPLETED_TIMEZONE`() {
        val completed = 1_000_000L
        val input = Entity(
            contentValuesOf(
                JtxContract.JtxICalObject.COMPLETED to completed,
                JtxContract.JtxICalObject.COMPLETED_TIMEZONE to "Z"
            )
        )
        val output = VToDo()

        handler.process(from = input, main = input, to = output)

        output.getProperty<XProperty>(JtxProperty.X_COMPLETEDTIMEZONE).getOrNull()?.value shouldBe "Z"
    }

    @Test
    fun `COMPLETED with blank COMPLETED_TIMEZONE has no X-COMPLETEDTIMEZONE`() {
        val completed = 1_700_000_000_000L
        val input = Entity(
            contentValuesOf(
                JtxContract.JtxICalObject.COMPLETED to completed,
                JtxContract.JtxICalObject.COMPLETED_TIMEZONE to "  "
            )
        )
        val output = VToDo()

        handler.process(from = input, main = input, to = output)

        assertSoftly(output) {
            getProperty<Completed>(Property.COMPLETED).getOrNull() shouldBe Completed(Instant.ofEpochMilli(completed))
            getProperty<XProperty>(JtxProperty.X_COMPLETEDTIMEZONE).getOrNull().shouldBeNull()
        }
    }

    @Test
    fun `COMPLETED with invalid COMPLETED_TIMEZONE has no X-COMPLETEDTIMEZONE`() {
        val completed = 1_700_000_000_000L
        val input = Entity(
            contentValuesOf(
                JtxContract.JtxICalObject.COMPLETED to completed,
                JtxContract.JtxICalObject.COMPLETED_TIMEZONE to "Not/AZone"
            )
        )
        val output = VToDo()

        handler.process(from = input, main = input, to = output)

        assertSoftly(output) {
            getProperty<Completed>(Property.COMPLETED).getOrNull() shouldBe Completed(Instant.ofEpochMilli(completed))
            getProperty<XProperty>(JtxProperty.X_COMPLETEDTIMEZONE).getOrNull().shouldBeNull()
        }
    }

    @Test
    fun `COMPLETED with TZ_ALLDAY is emitted as DATE`() {
        val completed = Instant.parse("2025-08-15T00:00:00Z").toEpochMilli()
        val input = Entity(
            contentValuesOf(
                JtxContract.JtxICalObject.COMPLETED to completed,
                JtxContract.JtxICalObject.COMPLETED_TIMEZONE to JtxContract.JtxICalObject.TZ_ALLDAY
            )
        )
        val output = VToDo()

        handler.process(from = input, main = input, to = output)

        assertSoftly(output) {
            getProperty<Completed>(Property.COMPLETED).getOrNull() shouldBe Completed(Instant.parse("2025-08-15T00:00:00Z"))
            getProperty<XProperty>(JtxProperty.X_COMPLETEDTIMEZONE).getOrNull()?.value shouldBe JtxContract.JtxICalObject.TZ_ALLDAY
        }
    }

    @Test
    fun `COMPLETED_TIMEZONE without COMPLETED is ignored`() {
        val input = Entity(contentValuesOf(JtxContract.JtxICalObject.COMPLETED_TIMEZONE to "Europe/Vienna"))
        val output = VToDo()

        handler.process(from = input, main = input, to = output)

        assertSoftly(output) {
            getProperty<Completed>(Property.COMPLETED).getOrNull().shouldBeNull()
            getProperty<XProperty>(JtxProperty.X_COMPLETEDTIMEZONE).getOrNull().shouldBeNull()
        }
    }

    @Test
    fun `COMPLETED is never added to VJOURNAL`() {
        val input = Entity(
            contentValuesOf(
                JtxContract.JtxICalObject.COMPLETED to 1_700_000_000_000L,
                JtxContract.JtxICalObject.COMPLETED_TIMEZONE to "Europe/Vienna"
            )
        )
        val output = VJournal()

        handler.process(from = input, main = input, to = output)

        assertSoftly(output) {
            getProperty<Completed>(Property.COMPLETED).getOrNull().shouldBeNull()
            getProperty<XProperty>(JtxProperty.X_COMPLETEDTIMEZONE).getOrNull().shouldBeNull()
        }
    }
}
