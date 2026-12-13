/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.mapping.calendar.handler

import android.content.ContentValues
import android.content.Entity
import android.provider.CalendarContract.Events
import androidx.core.content.contentValuesOf
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import net.fortuna.ical4j.model.Property
import net.fortuna.ical4j.model.component.VEvent
import net.fortuna.ical4j.model.property.Transp
import net.fortuna.ical4j.model.property.immutable.ImmutableTransp
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.jvm.optionals.getOrNull

@RunWith(RobolectricTestRunner::class)
class AvailabilityHandlerTest {

    private val handler = AvailabilityHandler()

    @Test
    fun `No availability`() {
        val result = VEvent()
        val entity = Entity(ContentValues())

        handler.process(entity, entity, result)

        // OPAQUE is default value
        result.transp.shouldBeNull()
    }

    @Test
    fun `Availability BUSY`() {
        val result = VEvent()
        val entity = Entity(contentValuesOf(
            Events.AVAILABILITY to Events.AVAILABILITY_BUSY
        ))

        handler.process(entity, entity, result)

        // OPAQUE is default value
        result.transp.shouldBeNull()
    }

    @Test
    fun `Availability FREE`() {
        val result = VEvent()
        val entity = Entity(contentValuesOf(
            Events.AVAILABILITY to Events.AVAILABILITY_FREE
        ))

        handler.process(entity, entity, result)

        result.transp shouldBe ImmutableTransp.TRANSPARENT
    }

    @Test
    fun `Availability TENTATIVE`() {
        val result = VEvent()
        val entity = Entity(contentValuesOf(
            Events.AVAILABILITY to Events.AVAILABILITY_TENTATIVE
        ))

        handler.process(entity, entity, result)

        // OPAQUE is default value
        result.transp.shouldBeNull()
    }

}

private val VEvent.transp: Transp?
    get() = getProperty<Transp>(Property.TRANSP).getOrNull()