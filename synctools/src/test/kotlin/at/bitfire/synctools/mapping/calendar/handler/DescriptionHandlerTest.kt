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
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class DescriptionHandlerTest {

    private val handler = DescriptionHandler()

    @Test
    fun `No description`() {
        val result = VEvent()
        val entity = Entity(ContentValues())

        handler.process(entity, entity, result)

        result.description.shouldBeNull()
    }

    @Test
    fun `Blank description`() {
        val entity = Entity(contentValuesOf(
            Events.DESCRIPTION to "   "
        ))
        val result = VEvent()

        handler.process(entity, entity, result)

        result.description.shouldBeNull()
    }

    @Test
    fun `Description with two words`() {
        val entity = Entity(contentValuesOf(
            Events.DESCRIPTION to "Two words "
        ))
        val result = VEvent()

        handler.process(entity, entity, result)

        result.description?.value shouldBe "Two words"
    }

}