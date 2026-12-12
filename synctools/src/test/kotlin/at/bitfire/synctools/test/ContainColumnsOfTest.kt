/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.test

import android.content.ContentValues
import android.content.Entity
import android.provider.CalendarContract.Attendees
import android.provider.CalendarContract.Events
import androidx.core.content.contentValuesOf
import at.bitfire.synctools.storage.MainItemAndExceptions
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.should
import io.kotest.matchers.shouldNot
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ContainColumnsOfTest {

    @Test
    fun `containColumnsOf() ContentValues with extra column matches`() {
        contentValuesOf("a" to 1, "b" to 2) should containColumnsOf(contentValuesOf("a" to 1L))
    }

    @Test
    fun `containColumnsOf() ContentValues with missing column does not match`() {
        shouldThrow<AssertionError> {
            contentValuesOf("a" to 1) should containColumnsOf(contentValuesOf("a" to 1, "b" to 2))
        }
    }

    @Test
    fun `containColumnsOf() ContentValues with different value does not match`() {
        shouldThrow<AssertionError> {
            contentValuesOf("a" to 1, "b" to 2) should containColumnsOf(contentValuesOf("a" to 2))
        }
    }

    @Test
    fun `containColumnsOf() Entity with extra columns in sub-value matches`() {
        val actual = Entity(contentValuesOf("a" to 1)).apply {
            addSubValue(Attendees.CONTENT_URI, contentValuesOf("email" to "a@example.com", "extra" to 1))
        }

        val expected = Entity(contentValuesOf("a" to 1)).apply {
            addSubValue(Attendees.CONTENT_URI, contentValuesOf("email" to "a@example.com"))
        }

        actual should containColumnsOf(expected)
    }

    @Test
    fun `containColumnsOf() Entity with extra sub-value does not match`() {
        val actual = Entity(ContentValues()).apply {
            addSubValue(Attendees.CONTENT_URI, contentValuesOf("email" to "a@example.com"))
        }

        val expected = Entity(ContentValues())

        shouldThrow<AssertionError> { actual should containColumnsOf(expected) }
    }

    @Test
    fun `containColumnsOf() MainItemAndExceptions with extra columns in exception matches`() {
        val actual = MainItemAndExceptions(
            Entity(contentValuesOf("a" to 1, "extra" to 1)),
            listOf(Entity(contentValuesOf(Events.ORIGINAL_INSTANCE_TIME to 1L, "extra" to 2)))
        )

        val expected = MainItemAndExceptions(
            Entity(contentValuesOf("a" to 1)),
            listOf(Entity(contentValuesOf(Events.ORIGINAL_INSTANCE_TIME to 1L)))
        )

        actual should containColumnsOf(expected)
    }

    @Test
    fun `containColumnsOf() negated with shouldNot`() {
        contentValuesOf("a" to 1) shouldNot containColumnsOf(contentValuesOf("a" to 2))
    }

}
