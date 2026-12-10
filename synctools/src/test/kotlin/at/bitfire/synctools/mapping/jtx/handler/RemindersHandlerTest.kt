/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.mapping.jtx.handler

import android.content.ContentValues
import android.content.Entity
import android.net.Uri
import androidx.core.content.contentValuesOf
import at.techbee.jtx.JtxContract
import io.kotest.assertions.assertSoftly
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldBeSingle
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import net.fortuna.ical4j.model.Parameter
import net.fortuna.ical4j.model.Property
import net.fortuna.ical4j.model.component.VAlarm
import net.fortuna.ical4j.model.component.VToDo
import net.fortuna.ical4j.model.parameter.Related
import net.fortuna.ical4j.model.property.Action
import net.fortuna.ical4j.model.property.Attach
import net.fortuna.ical4j.model.property.Description
import net.fortuna.ical4j.model.property.Duration
import net.fortuna.ical4j.model.property.Repeat
import net.fortuna.ical4j.model.property.Summary
import net.fortuna.ical4j.model.property.Trigger
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.Instant
import kotlin.jvm.optionals.getOrNull

@RunWith(RobolectricTestRunner::class)
class RemindersHandlerTest {

    private val handler = RemindersHandler()

    @Test
    fun `No alarm sub-values`() {
        val input = Entity(ContentValues())
        val output = VToDo()

        handler.process(from = input, main = input, to = output)

        output.alarms.shouldBeEmpty()
    }

    @Test
    fun `Sub-values with a different URI are ignored`() {
        val input = Entity(ContentValues())
        input.addSubValue(
            Uri.parse("content://at.techbee.jtx/other"),
            contentValuesOf(JtxContract.JtxAlarm.ACTION to "DISPLAY")
        )
        val output = VToDo()

        handler.process(from = input, main = input, to = output)

        output.alarms.shouldBeEmpty()
    }

    @Test
    fun `Alarm with ACTION`() {
        val input = Entity(ContentValues())
        input.addSubValue(
            JtxContract.JtxAlarm.CONTENT_URI,
            contentValuesOf(
                JtxContract.JtxAlarm.ACTION to "DISPLAY",
                JtxContract.JtxAlarm.TRIGGER_RELATIVE_DURATION to "-PT15M"
            )
        )
        val output = VToDo()

        handler.process(from = input, main = input, to = output)

        val alarm = output.alarms.first()
        alarm.actionProperty?.value shouldBe "DISPLAY"
    }

    @Test
    fun `Alarm with ATTACH`() {
        val input = Entity(ContentValues())
        input.addSubValue(
            JtxContract.JtxAlarm.CONTENT_URI,
            contentValuesOf(
                JtxContract.JtxAlarm.ATTACH to "https://example.com/sound.wav",
                JtxContract.JtxAlarm.TRIGGER_RELATIVE_DURATION to "-PT5M"
            )
        )
        val output = VToDo()

        handler.process(from = input, main = input, to = output)

        val alarm = output.alarms.first()
        val attach = alarm.getProperty<Attach>(Property.ATTACH).getOrNull()
        attach?.uri?.toString() shouldBe "https://example.com/sound.wav"
    }

    @Test
    fun `Alarm with invalid ATTACH is skipped`() {
        val input = Entity(ContentValues())
        input.addSubValue(
            JtxContract.JtxAlarm.CONTENT_URI,
            contentValuesOf(
                JtxContract.JtxAlarm.ATTACH to "not a valid uri with spaces",
                JtxContract.JtxAlarm.TRIGGER_RELATIVE_DURATION to "-PT5M"
            )
        )
        val output = VToDo()

        handler.process(from = input, main = input, to = output)

        val alarm = output.alarms.first()
        alarm.getProperty<Attach>(Property.ATTACH).getOrNull().shouldBeNull()
    }

    @Test
    fun `Alarm with DESCRIPTION`() {
        val input = Entity(ContentValues())
        input.addSubValue(
            JtxContract.JtxAlarm.CONTENT_URI,
            contentValuesOf(
                JtxContract.JtxAlarm.DESCRIPTION to "Don't forget!",
                JtxContract.JtxAlarm.TRIGGER_RELATIVE_DURATION to "-PT5M"
            )
        )
        val output = VToDo()

        handler.process(from = input, main = input, to = output)

        val alarm = output.alarms.first()
        alarm.getProperty<Description>(Property.DESCRIPTION).getOrNull()?.value shouldBe "Don't forget!"
    }

    @Test
    fun `Alarm with DURATION`() {
        val input = Entity(ContentValues())
        input.addSubValue(
            JtxContract.JtxAlarm.CONTENT_URI,
            contentValuesOf(
                JtxContract.JtxAlarm.DURATION to "PT1H",
                JtxContract.JtxAlarm.TRIGGER_RELATIVE_DURATION to "-PT5M"
            )
        )
        val output = VToDo()

        handler.process(from = input, main = input, to = output)

        val alarm = output.alarms.first()
        alarm.getProperty<Duration>(Property.DURATION).getOrNull().shouldNotBeNull()
    }

    @Test
    fun `Alarm with REPEAT`() {
        val input = Entity(ContentValues())
        input.addSubValue(
            JtxContract.JtxAlarm.CONTENT_URI,
            contentValuesOf(
                JtxContract.JtxAlarm.REPEAT to "3",
                JtxContract.JtxAlarm.TRIGGER_RELATIVE_DURATION to "-PT5M"
            )
        )
        val output = VToDo()

        handler.process(from = input, main = input, to = output)

        val alarm = output.alarms.first()
        alarm.getProperty<Repeat>(Property.REPEAT).getOrNull()?.value shouldBe "3"
    }

    @Test
    fun `Alarm with SUMMARY`() {
        val input = Entity(ContentValues())
        input.addSubValue(
            JtxContract.JtxAlarm.CONTENT_URI,
            contentValuesOf(
                JtxContract.JtxAlarm.SUMMARY to "Reminder",
                JtxContract.JtxAlarm.TRIGGER_RELATIVE_DURATION to "-PT5M"
            )
        )
        val output = VToDo()

        handler.process(from = input, main = input, to = output)

        val alarm = output.alarms.first()
        alarm.getProperty<Summary>(Property.SUMMARY).getOrNull()?.value shouldBe "Reminder"
    }

    @Test
    fun `Alarm with unknown properties in OTHER`() {
        val input = Entity(ContentValues())
        input.addSubValue(
            JtxContract.JtxAlarm.CONTENT_URI,
            contentValuesOf(
                JtxContract.JtxAlarm.OTHER to """{"X-CUSTOM-PROP":"custom-value"}""",
                JtxContract.JtxAlarm.TRIGGER_RELATIVE_DURATION to "-PT5M"
            )
        )
        val output = VToDo()

        handler.process(from = input, main = input, to = output)

        val alarm = output.alarms.first()
        alarm.getProperty<net.fortuna.ical4j.model.property.XProperty>("X-CUSTOM-PROP").getOrNull().shouldNotBeNull()
    }

    @Test
    fun `Alarm with reserved property names in OTHER`() {
        val input = Entity(ContentValues())
        input.addSubValue(
            JtxContract.JtxAlarm.CONTENT_URI,
            contentValuesOf(
                JtxContract.JtxAlarm.ACTION to "DISPLAY",
                JtxContract.JtxAlarm.DESCRIPTION to "Default Tasks.org description",
                JtxContract.JtxAlarm.TRIGGER_RELATIVE_DURATION to "PT0S",
                // stale/corrupted OTHER blob with different values than the dedicated columns above - must be ignored entirely
                JtxContract.JtxAlarm.OTHER to """{"ACTION":"AUDIO","DESCRIPTION":"stale description","TRIGGER":"PT99H","X-CUSTOM-PROP":"custom-value"}"""
            )
        )
        val output = VToDo()

        handler.process(from = input, main = input, to = output)

        assertSoftly(output.alarms.first()) {
            getProperties<Action>(Property.ACTION).map { it.value } shouldBe listOf("DISPLAY")
            getProperties<Description>(Property.DESCRIPTION).map { it.value } shouldBe listOf("Default Tasks.org description")
            getProperties<Trigger>(Property.TRIGGER).shouldBeSingle().duration shouldBe java.time.Duration.ofSeconds(0)
            getProperty<net.fortuna.ical4j.model.property.XProperty>("X-CUSTOM-PROP").getOrNull().shouldNotBeNull()
        }
    }

    @Test
    fun `Trigger with relative duration`() {
        val input = Entity(ContentValues())
        input.addSubValue(
            JtxContract.JtxAlarm.CONTENT_URI,
            contentValuesOf(JtxContract.JtxAlarm.TRIGGER_RELATIVE_DURATION to "-PT15M")
        )
        val output = VToDo()

        handler.process(from = input, main = input, to = output)

        assertSoftly(output.alarms.first().triggerProperty.shouldNotBeNull()) {
            duration shouldBe java.time.Duration.ofMinutes(-15)
            getParameter<Related>(Parameter.RELATED).getOrNull().shouldBeNull()
        }
    }

    @Test
    fun `Trigger with relative duration and RELATED to END`() {
        val input = Entity(ContentValues())
        input.addSubValue(
            JtxContract.JtxAlarm.CONTENT_URI,
            contentValuesOf(
                JtxContract.JtxAlarm.TRIGGER_RELATIVE_DURATION to "-PT5M",
                JtxContract.JtxAlarm.TRIGGER_RELATIVE_TO to "END"
            )
        )
        val output = VToDo()

        handler.process(from = input, main = input, to = output)

        assertSoftly(output.alarms.first().triggerProperty.shouldNotBeNull()) {
            duration shouldBe java.time.Duration.ofMinutes(-5)
            getParameter<Related>(Parameter.RELATED).getOrNull()?.value shouldBe "END"
        }
    }

    @Test
    fun `Trigger with absolute time`() {
        val epochMs = 1_700_000_000_000L
        val input = Entity(ContentValues())
        input.addSubValue(
            JtxContract.JtxAlarm.CONTENT_URI,
            contentValuesOf(JtxContract.JtxAlarm.TRIGGER_TIME to epochMs)
        )
        val output = VToDo()

        handler.process(from = input, main = input, to = output)

        output.alarms.first().triggerProperty.shouldNotBeNull().date shouldBe Instant.ofEpochMilli(epochMs)
    }

    @Test
    fun `Trigger with absolute time and TRIGGER_TIMEZONE is ignored (UTC property)`() {
        val epochMs = 1_700_000_000_000L
        val input = Entity(ContentValues())
        input.addSubValue(
            JtxContract.JtxAlarm.CONTENT_URI,
            contentValuesOf(
                JtxContract.JtxAlarm.TRIGGER_TIME to epochMs,
                JtxContract.JtxAlarm.TRIGGER_TIMEZONE to "Europe/Vienna"
            )
        )
        val output = VToDo()

        handler.process(from = input, main = input, to = output)

        // TRIGGER is always UTC per RFC 5545; timezone field has no effect
        output.alarms.first().triggerProperty.shouldNotBeNull().date shouldBe Instant.ofEpochMilli(epochMs)
    }

    @Test
    fun `No trigger when neither duration nor time is set`() {
        val input = Entity(ContentValues())
        input.addSubValue(
            JtxContract.JtxAlarm.CONTENT_URI,
            contentValuesOf(JtxContract.JtxAlarm.ACTION to "DISPLAY")
        )
        val output = VToDo()

        handler.process(from = input, main = input, to = output)

        output.alarms.first().triggerProperty.shouldBeNull()
    }

    @Test
    fun `Multiple alarms`() {
        val input = Entity(ContentValues())
        input.addSubValue(
            JtxContract.JtxAlarm.CONTENT_URI,
            contentValuesOf(JtxContract.JtxAlarm.TRIGGER_RELATIVE_DURATION to "-PT15M")
        )
        input.addSubValue(
            JtxContract.JtxAlarm.CONTENT_URI,
            contentValuesOf(JtxContract.JtxAlarm.TRIGGER_RELATIVE_DURATION to "-PT30M")
        )
        val output = VToDo()

        handler.process(from = input, main = input, to = output)

        output.alarms shouldHaveSize 2
    }
}

private val VAlarm.actionProperty: Action?
    get() = getProperty<Action>(Property.ACTION).getOrNull()

private val VAlarm.triggerProperty: Trigger?
    get() = getProperty<Trigger>(Property.TRIGGER).getOrNull()
