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
        assertSoftly(result.entityValues) {
            containsKey(Events.TITLE) shouldBe true
            get(Events.TITLE).shouldBeNull()
        }
    }

    @Test
    fun `SUMMARY is blank`() {
        val result = Entity(ContentValues())
        builder.build(
            from = VEvent(propertyListOf(Summary(""))),
            main = VEvent(),
            to = result
        )
        assertSoftly(result.entityValues) {
            containsKey(Events.TITLE) shouldBe true
            get(Events.TITLE).shouldBeNull()
        }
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