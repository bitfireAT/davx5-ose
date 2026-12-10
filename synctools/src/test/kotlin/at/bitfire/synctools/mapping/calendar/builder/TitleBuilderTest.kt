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
import net.fortuna.ical4j.model.property.Summary
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class TitleBuilderTest {

    private val builder = TitleBuilder()

    @Test
    fun `No SUMMARY`() {
        val result = Entity(ContentValues())

        builder.build(
            from = VEvent(),
            main = VEvent(),
            to = result
        )

        result.entityValues shouldMatchIgnoringExtraFields contentValuesOf(Events.TITLE to null)
    }

    @Test
    fun `SUMMARY is blank`() {
        val result = Entity(ContentValues())

        builder.build(
            from = VEvent(propertyListOf(Summary(""))),
            main = VEvent(),
            to = result
        )

        result.entityValues shouldMatchIgnoringExtraFields contentValuesOf(Events.TITLE to null)
    }

    @Test
    fun `SUMMARY is text`() {
        val result = Entity(ContentValues())

        builder.build(
            from = VEvent(propertyListOf(Summary("Event Summary"))),
            main = VEvent(),
            to = result
        )

        result.entityValues.getAsString(Events.TITLE) shouldBe "Event Summary"
    }

}