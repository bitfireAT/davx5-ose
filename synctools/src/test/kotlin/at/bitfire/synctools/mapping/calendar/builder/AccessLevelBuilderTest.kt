/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.mapping.calendar.builder

import android.content.ContentValues
import android.content.Entity
import android.provider.CalendarContract.Events
import android.provider.CalendarContract.ExtendedProperties
import androidx.core.content.contentValuesOf
import at.bitfire.synctools.icalendar.propertyListOf
import at.bitfire.synctools.mapping.UnknownProperty
import io.kotest.assertions.assertSoftly
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldBeSingle
import io.kotest.matchers.shouldBe
import net.fortuna.ical4j.model.component.VEvent
import net.fortuna.ical4j.model.property.Clazz
import net.fortuna.ical4j.model.property.immutable.ImmutableClazz
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class AccessLevelBuilderTest {

    private val builder = AccessLevelBuilder()

    @Test
    fun `No classification`() {
        val result = Entity(ContentValues())

        builder.build(
            from = VEvent(),
            main = VEvent(),
            to = result
        )

        assertSoftly(result) {
            entityValues shouldBe contentValuesOf(
                Events.ACCESS_LEVEL to Events.ACCESS_DEFAULT
            )
            subValues.shouldBeEmpty()
        }
    }

    @Test
    fun `Classification is PUBLIC`() {
        val result = Entity(ContentValues())

        builder.build(
            from = VEvent(propertyListOf(ImmutableClazz.PUBLIC)),
            main = VEvent(),
            to = result
        )

        assertSoftly(result) {
            entityValues shouldBe contentValuesOf(
                Events.ACCESS_LEVEL to Events.ACCESS_PUBLIC
            )
            subValues.shouldBeEmpty()
        }
    }

    @Test
    fun `Classification is PRIVATE`() {
        val result = Entity(ContentValues())

        builder.build(
            from = VEvent(propertyListOf(ImmutableClazz.PRIVATE)),
            main = VEvent(),
            to = result
        )

        assertSoftly(result) {
            entityValues shouldBe contentValuesOf(
                Events.ACCESS_LEVEL to Events.ACCESS_PRIVATE
            )
            subValues.shouldBeEmpty()
        }
    }

    @Test
    fun `Classification is CONFIDENTIAL`() {
        val result = Entity(ContentValues())

        builder.build(
            from = VEvent(propertyListOf(ImmutableClazz.CONFIDENTIAL)),
            main = VEvent(),
            to = result
        )

        assertSoftly(result) {
            entityValues shouldBe contentValuesOf(
                Events.ACCESS_LEVEL to Events.ACCESS_CONFIDENTIAL
            )
            subValues.shouldBeSingle().values shouldBe contentValuesOf(
                ExtendedProperties.NAME to UnknownProperty.CONTENT_ITEM_TYPE,
                ExtendedProperties.VALUE to "[\"CLASS\",\"CONFIDENTIAL\"]"
            )
        }
    }

    @Test
    fun `Classification is custom value`() {
        val result = Entity(ContentValues())

        builder.build(
            from = VEvent(propertyListOf(Clazz("TOP-SECRET"))),
            main = VEvent(),
            to = result
        )

        assertSoftly(result) {
            entityValues shouldBe contentValuesOf(
                Events.ACCESS_LEVEL to Events.ACCESS_PRIVATE
            )
            subValues.shouldBeSingle().values shouldBe contentValuesOf(
                ExtendedProperties.NAME to UnknownProperty.CONTENT_ITEM_TYPE,
                ExtendedProperties.VALUE to "[\"CLASS\",\"TOP-SECRET\"]"
            )
        }
    }

}