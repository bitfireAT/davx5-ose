/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.mapping.calendar.builder

import android.content.ContentValues
import android.content.Entity
import android.provider.CalendarContract.Reminders
import androidx.core.content.contentValuesOf
import at.bitfire.dateTimeValue
import at.bitfire.synctools.icalendar.plusAssign
import at.bitfire.synctools.icalendar.propertyListOf
import at.bitfire.synctools.test.containColumnsOf
import at.bitfire.synctools.util.getTimeZoneOrThrow
import io.kotest.assertions.assertSoftly
import io.kotest.matchers.collections.shouldBeSingle
import io.kotest.matchers.optional.shouldBePresent
import io.kotest.matchers.should
import io.kotest.matchers.shouldBe
import net.fortuna.ical4j.model.ComponentList
import net.fortuna.ical4j.model.Property
import net.fortuna.ical4j.model.TimeZoneRegistryFactory
import net.fortuna.ical4j.model.component.VAlarm
import net.fortuna.ical4j.model.component.VEvent
import net.fortuna.ical4j.model.parameter.Related
import net.fortuna.ical4j.model.property.Action
import net.fortuna.ical4j.model.property.DtEnd
import net.fortuna.ical4j.model.property.DtStart
import net.fortuna.ical4j.model.property.Trigger
import net.fortuna.ical4j.model.property.immutable.ImmutableAction
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.Duration
import java.time.Instant
import java.time.Period

@RunWith(RobolectricTestRunner::class)
class RemindersBuilderTest {

    private val tzRegistry = TimeZoneRegistryFactory.getInstance().createRegistry()
    private val tzShanghai = tzRegistry.getTimeZoneOrThrow("Asia/Shanghai")
    private val tzVienna = tzRegistry.getTimeZoneOrThrow("Europe/Vienna")

    private val builder = RemindersBuilder()

    @Test
    fun `No trigger`() {
        val result = Entity(ContentValues())

        builder.build(
            from = VEvent().apply {
                this += DtStart(Instant.now())
                this += VAlarm()
            },
            main = VEvent(),
            to = result
        )

        assertReminder(result,
            Reminders.METHOD to Reminders.METHOD_DEFAULT,
            Reminders.MINUTES to Reminders.MINUTES_DEFAULT
        )
    }

    @Test
    fun `Trigger TYPE is AUDIO`() {
        val result = Entity(ContentValues())

        builder.build(
            from = VEvent().apply {
                this += DtStart(Instant.now())
                this += VAlarm(Duration.ofMinutes(-10)).apply {
                    this += ImmutableAction.AUDIO
                }
            },
            main = VEvent(),
            to = result
        )

        assertReminder(result,
            Reminders.METHOD to Reminders.METHOD_ALERT,
            Reminders.MINUTES to 10
        )
    }

    @Test
    fun `Trigger TYPE is DISPLAY`() {
        val result = Entity(ContentValues())

        builder.build(
            from = VEvent().apply {
                this += DtStart(Instant.now())
                this += VAlarm(Duration.ofMinutes(-10)).apply {
                    this += ImmutableAction.DISPLAY
                }
            },
            main = VEvent(),
            to = result
        )

        assertReminder(result,
            Reminders.METHOD to Reminders.METHOD_ALERT,
            Reminders.MINUTES to 10
        )
    }

    @Test
    fun `Trigger TYPE is EMAIL`() {
        val result = Entity(ContentValues())

        builder.build(
            from = VEvent().apply {
                this += DtStart(Instant.now())
                this += VAlarm(Duration.ofSeconds(-120)).apply {
                    this += ImmutableAction.EMAIL
                }
            },
            main = VEvent(),
            to = result
        )

        assertReminder(result,
            Reminders.METHOD to Reminders.METHOD_EMAIL,
            Reminders.MINUTES to 2
        )
    }

    @Test
    fun `Trigger TYPE is custom`() {
        val result = Entity(ContentValues())

        builder.build(
            from = VEvent().apply {
                this += DtStart(Instant.now())
                this += VAlarm(Duration.ofSeconds(-120)).apply {
                    this += Action("X-CUSTOM")
                }
            },
            main = VEvent(),
            to = result
        )

        assertReminder(result,
            Reminders.METHOD to Reminders.METHOD_DEFAULT,
            Reminders.MINUTES to 2
        )
    }

    @Test
    fun `Trigger is relative to start and a DURATION`() {
        val result = Entity(ContentValues())

        builder.build(
            from = VEvent().apply {
                this += DtStart(dateTimeValue("20260508T120000Z"))
                this += VAlarm(Period.ofDays(-1))
            },
            main = VEvent(),
            to = result
        )

        assertReminder(result, Reminders.MINUTES to 1440)
    }

    @Test
    fun `Trigger is relative to start and a DURATION less than one minute`() {
        val result = Entity(ContentValues())

        builder.build(
            from = VEvent().apply {
                this += DtStart(Instant.now())
                this += VAlarm(Duration.ofSeconds(-10))
            },
            main = VEvent(),
            to = result
        )

        assertReminder(result, Reminders.MINUTES to 0)
    }

    @Test
    fun `Trigger is relative to start and a positive DURATION`() {
        val result = Entity(ContentValues())

        builder.build(
            from = VEvent().apply {
                this += DtStart(Instant.now())
                this += VAlarm(Duration.ofMinutes(10))
            },
            main = VEvent(),
            to = result
        )

        // positive duration -> reminder is AFTER reference time -> negative minutes field
        assertReminder(result, Reminders.MINUTES to -10)
    }

    @Test
    fun `Trigger is relative to end and a DURATION`() {
        val result = Entity(ContentValues())

        builder.build(
            from = VEvent(propertyListOf(
                DtStart(dateTimeValue("20200621T120000", tzVienna)),
                DtEnd(dateTimeValue("20200621T140000", tzVienna))
            ), ComponentList(listOf(
                VAlarm(Period.ofDays(-1)).apply {
                    triggerProperty.add<Trigger>(Related.END)
                }
            ))),
            main = VEvent(),
            to = result
        )

        assertReminder(result, Reminders.MINUTES to 1320)
    }

    @Test
    fun `Trigger is relative to end and a DURATION less than one minute`() {
        val result = Entity(ContentValues())

        builder.build(
            from = VEvent(propertyListOf(
                DtStart(dateTimeValue("20200621T120000", tzVienna)),
                DtEnd(dateTimeValue("20200621T140000", tzVienna))
            ), ComponentList(listOf(
                VAlarm(Duration.ofSeconds(-7240)).apply {
                    triggerProperty.add<Trigger>(Related.END)
                }
            ))),
            main = VEvent(),
            to = result
        )

        assertReminder(result, Reminders.MINUTES to 0)
    }

    @Test
    fun `Trigger is relative to end and a positive DURATION`() {
        val result = Entity(ContentValues())

        builder.build(
            from = VEvent(propertyListOf(
                DtStart(dateTimeValue("20200621T120000", tzVienna)),
                DtEnd(dateTimeValue("20200621T140000", tzVienna))
            ), ComponentList(listOf(
                VAlarm(Duration.ofMinutes(10)).apply {
                    triggerProperty.add<Trigger>(Related.END)
                }
            ))),
            main = VEvent(),
            to = result
        )

        // positive duration -> reminder is AFTER reference time -> negative minutes field
        assertReminder(result, Reminders.MINUTES to -130)
    }

    @Test
    fun `Trigger is absolute`() {
        val result = Entity(ContentValues())

        builder.build(
            from = VEvent(propertyListOf(
                DtStart(dateTimeValue("20200621T120000", tzVienna))
            ), ComponentList(listOf(
                VAlarm(dateTimeValue("20200621T110000", tzVienna).toInstant())
            ))),
            main = VEvent(),
            to = result
        )

        // positive duration -> reminder is AFTER reference time -> negative minutes field
        assertReminder(result, Reminders.MINUTES to 60)
    }

    @Test
    fun `Trigger is absolute and in other time zone`() {
        val result = Entity(ContentValues())

        builder.build(
            from = VEvent(propertyListOf(
                DtStart(dateTimeValue("20200621T120000", tzVienna))
            ), ComponentList(listOf(
                VAlarm(dateTimeValue("20200621T110000", tzShanghai).toInstant())
            ))),
            main = VEvent(),
            to = result
        )

        assertReminder(result, Reminders.MINUTES to 420)
    }


    // helpers

    private fun assertReminder(result: Entity, vararg expected: Pair<String, Any?>) {
        assertSoftly(result.subValues.shouldBeSingle()) {
            uri shouldBe Reminders.CONTENT_URI
            values should containColumnsOf(contentValuesOf(*expected))
        }
    }

}

private val VAlarm.triggerProperty: Trigger
    get() = getProperty<Trigger>(Property.TRIGGER).shouldBePresent()
