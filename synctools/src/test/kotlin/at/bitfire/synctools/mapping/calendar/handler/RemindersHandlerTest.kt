/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.mapping.calendar.handler

import android.content.ContentValues
import android.content.Entity
import android.provider.CalendarContract.Reminders
import androidx.core.content.contentValuesOf
import io.kotest.assertions.assertSoftly
import io.kotest.matchers.collections.shouldBeSingle
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.optional.shouldBePresent
import io.kotest.matchers.shouldBe
import net.fortuna.ical4j.model.Property
import net.fortuna.ical4j.model.component.VAlarm
import net.fortuna.ical4j.model.component.VEvent
import net.fortuna.ical4j.model.property.Action
import net.fortuna.ical4j.model.property.Trigger
import net.fortuna.ical4j.model.property.immutable.ImmutableAction
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.Duration
import kotlin.jvm.optionals.getOrNull

@RunWith(RobolectricTestRunner::class)
class RemindersHandlerTest {

    private val accountName = "user@example.com"
    private val handler = RemindersHandler(accountName)

    @Test
    fun `Email reminder`() {
        // account name looks like an email address
        assumeTrue(accountName.endsWith("@example.com"))
        val entity = Entity(ContentValues())
        entity.addSubValue(Reminders.CONTENT_URI, contentValuesOf(
            Reminders.METHOD to Reminders.METHOD_EMAIL,
            Reminders.MINUTES to 10
        ))
        val result = VEvent()

        handler.process(entity, entity, result)

        assertSoftly(result.alarms.shouldBeSingle()) {
            actionProperty shouldBe ImmutableAction.EMAIL
            summary.shouldNotBeNull()
            description.shouldNotBeNull()
        }
    }

    @Test
    fun `Email reminder (account name is not an email address)`() {
        // test account name that doesn't look like an email address
        val nonEmailAccountName = "ical4android"
        val handler2 = RemindersHandler(nonEmailAccountName)
        val entity = Entity(ContentValues())
        entity.addSubValue(Reminders.CONTENT_URI, contentValuesOf(
            Reminders.METHOD to Reminders.METHOD_EMAIL,
            Reminders.MINUTES to 10
        ))
        val result = VEvent()

        handler2.process(entity, entity, result)

        assertSoftly(result.alarms.shouldBeSingle()) {
            actionProperty shouldBe ImmutableAction.DISPLAY
            description.shouldNotBeNull()
        }
    }

    @Test
    fun `Non-email reminder`() {
        for (type in arrayOf(null, Reminders.METHOD_ALARM, Reminders.METHOD_ALERT, Reminders.METHOD_DEFAULT, Reminders.METHOD_SMS)) {
            val entity = Entity(ContentValues())
            entity.addSubValue(Reminders.CONTENT_URI, contentValuesOf(
                Reminders.METHOD to type,
                Reminders.MINUTES to 10
            ))
            val result = VEvent()

            handler.process(entity, entity, result)

            assertSoftly(result.alarms.shouldBeSingle()) {
                actionProperty shouldBe ImmutableAction.DISPLAY
                description.shouldNotBeNull()
            }
        }
    }


    @Test
    fun `Number of minutes is positive`() {
        val entity = Entity(ContentValues())
        entity.addSubValue(Reminders.CONTENT_URI, contentValuesOf(
            Reminders.METHOD to Reminders.METHOD_ALERT,
            Reminders.MINUTES to 10
        ))
        val result = VEvent()

        handler.process(entity, entity, result)

        result.alarms.shouldBeSingle().triggerProperty.duration shouldBe Duration.ofMinutes(-10)
    }

    @Test
    fun `Number of minutes is negative`() {
        val entity = Entity(ContentValues())
        entity.addSubValue(Reminders.CONTENT_URI, contentValuesOf(
            Reminders.METHOD to Reminders.METHOD_ALERT,
            Reminders.MINUTES to -10
        ))
        val result = VEvent()

        handler.process(entity, entity, result)

        result.alarms.shouldBeSingle().triggerProperty.duration shouldBe Duration.ofMinutes(10)
    }

}

private val VAlarm.actionProperty: Action?
    get() = getProperty<Action>(Property.ACTION).getOrNull()

private val VAlarm.triggerProperty: Trigger
    get() = getProperty<Trigger>(Property.TRIGGER).shouldBePresent()
