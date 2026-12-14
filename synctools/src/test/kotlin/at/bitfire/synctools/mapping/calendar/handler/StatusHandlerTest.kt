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
import net.fortuna.ical4j.model.component.VEvent
import net.fortuna.ical4j.model.property.immutable.ImmutableStatus
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class StatusHandlerTest {

    private val handler = StatusHandler()

    @Test
    fun `No status`() {
        val result = VEvent()
        val entity = Entity(ContentValues())

        handler.process(entity, entity, result)

        result.status.shouldBeNull()
    }

    @Test
    fun `Status CONFIRMED`() {
        val result = VEvent()
        val entity = Entity(contentValuesOf(
            Events.STATUS to Events.STATUS_CONFIRMED
        ))

        handler.process(entity, entity, result)

        result.status shouldBe ImmutableStatus.VEVENT_CONFIRMED
    }

    @Test
    fun `Status TENTATIVE`() {
        val result = VEvent()
        val entity = Entity(contentValuesOf(
            Events.STATUS to Events.STATUS_TENTATIVE
        ))

        handler.process(entity, entity, result)

        result.status shouldBe ImmutableStatus.VEVENT_TENTATIVE
    }

    @Test
    fun `Status CANCELLED`() {
        val result = VEvent()
        val entity = Entity(contentValuesOf(
            Events.STATUS to Events.STATUS_CANCELED
        ))

        handler.process(entity, entity, result)

        result.status shouldBe ImmutableStatus.VEVENT_CANCELLED
    }

}