/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.mapping.calendar.builder

import android.content.ContentValues
import android.content.Entity
import android.provider.CalendarContract.ExtendedProperties
import androidx.core.content.contentValuesOf
import at.bitfire.synctools.icalendar.plusAssign
import at.bitfire.synctools.storage.calendar.EventsContract
import at.bitfire.synctools.test.shouldMatch
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldBeSingle
import net.fortuna.ical4j.model.TextList
import net.fortuna.ical4j.model.component.VEvent
import net.fortuna.ical4j.model.property.Categories
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class CategoriesBuilderTest {

    private val builder = CategoriesBuilder()

    @Test
    fun `Two CATEGORIES (including backslash)`() {
        val result = Entity(ContentValues())
        builder.build(
            from = VEvent().apply {
                this += Categories(TextList("Cat 1", "Cat\\2"))
            },
            main = VEvent(),
            to = result
        )
        result.subValues.shouldBeSingle().values shouldMatch contentValuesOf(
            ExtendedProperties.NAME to EventsContract.EXTNAME_CATEGORIES,
            ExtendedProperties.VALUE to "Cat 1\\Cat2"
        )
    }

    @Test
    fun `No CATEGORIES`() {
        val result = Entity(ContentValues())
        builder.build(
            from = VEvent(),
            main = VEvent(),
            to = result
        )
        result.subValues.shouldBeEmpty()
    }

}