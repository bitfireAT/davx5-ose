/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.mapping.calendar.builder

import android.content.ContentValues
import android.content.Entity
import android.provider.CalendarContract.Events
import androidx.core.content.contentValuesOf
import at.bitfire.synctools.icalendar.propertyListOf
import at.bitfire.synctools.test.shouldMatchIgnoringExtraFields
import io.kotest.matchers.shouldBe
import net.fortuna.ical4j.model.component.VEvent
import net.fortuna.ical4j.model.property.immutable.ImmutableTransp
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class AvailabilityBuilderTest {

    private val builder = AvailabilityBuilder()

    @Test
    fun `No transparency`() {
        val result = Entity(ContentValues())

        builder.build(
            from = VEvent(),
            main = VEvent(),
            to = result
        )

        result.entityValues shouldMatchIgnoringExtraFields contentValuesOf(
            Events.AVAILABILITY to Events.AVAILABILITY_BUSY
        )
    }

    @Test
    fun `Transparency is OPAQUE`() {
        val result = Entity(ContentValues())

        builder.build(
            from = VEvent(propertyListOf(ImmutableTransp.OPAQUE)),
            main = VEvent(),
            to = result
        )

        result.entityValues.get(Events.AVAILABILITY) shouldBe Events.AVAILABILITY_BUSY
    }

    @Test
    fun `Transparency is TRANSPARENT`() {
        val result = Entity(ContentValues())

        builder.build(
            from = VEvent(propertyListOf(ImmutableTransp.TRANSPARENT)),
            main = VEvent(),
            to = result
        )

        result.entityValues.get(Events.AVAILABILITY) shouldBe Events.AVAILABILITY_FREE
    }

}