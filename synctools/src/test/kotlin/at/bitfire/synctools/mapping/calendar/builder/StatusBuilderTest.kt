/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.mapping.calendar.builder

import android.content.ContentValues
import android.content.Entity
import android.provider.CalendarContract.Events
import at.bitfire.synctools.icalendar.propertyListOf
import io.kotest.assertions.assertSoftly
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import net.fortuna.ical4j.model.component.VEvent
import net.fortuna.ical4j.model.property.immutable.ImmutableStatus
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class StatusBuilderTest {

    private val builder = StatusBuilder()

    @Test
    fun `No STATUS`() {
        val result = Entity(ContentValues())
        builder.build(
            from = VEvent(),
            main = VEvent(),
            to = result
        )
        assertSoftly(result.entityValues) {
            containsKey(Events.STATUS) shouldBe true
            get(Events.STATUS).shouldBeNull()
        }
    }

    @Test
    fun `STATUS is CONFIRMED`() {
        val result = Entity(ContentValues())
        builder.build(
            from = VEvent(propertyListOf(ImmutableStatus.VEVENT_CONFIRMED)),
            main = VEvent(),
            to = result
        )
        result.entityValues.getAsInteger(Events.STATUS) shouldBe Events.STATUS_CONFIRMED
    }

    @Test
    fun `STATUS is CANCELLED`() {
        val result = Entity(ContentValues())
        builder.build(
            from = VEvent(propertyListOf(ImmutableStatus.VEVENT_CANCELLED)),
            main = VEvent(),
            to = result
        )
        result.entityValues.getAsInteger(Events.STATUS) shouldBe Events.STATUS_CANCELED
    }

    @Test
    fun `STATUS is TENTATIVE`() {
        val result = Entity(ContentValues())
        builder.build(
            from = VEvent(propertyListOf(ImmutableStatus.VEVENT_TENTATIVE)),
            main = VEvent(),
            to = result
        )
        result.entityValues.getAsInteger(Events.STATUS) shouldBe Events.STATUS_TENTATIVE
    }

    @Test
    fun `STATUS is invalid (for VEVENT)`() {
        val result = Entity(ContentValues())
        builder.build(
            from = VEvent(propertyListOf(ImmutableStatus.VTODO_IN_PROCESS)),
            main = VEvent(),
            to = result
        )
        result.entityValues.getAsInteger(Events.STATUS) shouldBe Events.STATUS_TENTATIVE
    }

}