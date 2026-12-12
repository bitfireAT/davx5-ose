/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.test

import android.content.ContentValues
import android.content.Entity
import android.net.Uri
import android.provider.CalendarContract.Attendees
import android.provider.CalendarContract.Events
import android.provider.CalendarContract.Reminders
import androidx.core.content.contentValuesOf
import at.bitfire.synctools.storage.MainItemAndExceptions
import at.techbee.jtx.JtxContract.JtxICalObject
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.shouldBe
import org.dmfs.tasks.contract.TaskContract.Tasks
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ProviderEqsTest {

    // ContentValuesEq

    @Test
    fun `ContentValues with Int and Long of same value are equal`() {
        contentValuesOf("a" to 1) shouldBe contentValuesOf("a" to 1L)
    }

    @Test
    fun `ContentValues with different value are not equal`() {
        shouldThrow<AssertionError> {
            contentValuesOf("a" to 1) shouldBe contentValuesOf("a" to 2)
        }
    }

    @Test
    fun `ContentValues with extra key are not equal`() {
        shouldThrow<AssertionError> {
            contentValuesOf("a" to 1, "b" to 2) shouldBe contentValuesOf("a" to 1)
        }
    }

    @Test
    fun `ContentValues with null value are not equal to missing key`() {
        shouldThrow<AssertionError> {
            contentValuesOf("a" to null) shouldBe ContentValues()
        }
    }


    // EntityEq

    @Test
    fun `Entity with equal values and sub-values are equal`() {
        val actual = entity(contentValuesOf("a" to 1), Attendees.CONTENT_URI to contentValuesOf("b" to 2))

        val expected = entity(contentValuesOf("a" to 1L), Attendees.CONTENT_URI to contentValuesOf("b" to 2L))

        actual shouldBe expected
    }

    @Test
    fun `Entity with different entityValues are not equal`() {
        shouldThrow<AssertionError> {
            entity(contentValuesOf("a" to 1)) shouldBe entity(contentValuesOf("a" to 2))
        }
    }

    @Test
    fun `Entity with different number of sub-values are not equal`() {
        val actual = entity(ContentValues(), Attendees.CONTENT_URI to contentValuesOf("b" to 1))

        val expected = entity(ContentValues())

        shouldThrow<AssertionError> { actual shouldBe expected }
    }

    @Test
    fun `Entity with second sub-value of same URI differing are not equal`() {
        val actual = entity(
            ContentValues(),
            Attendees.CONTENT_URI to contentValuesOf("email" to "a@example.com"),
            Attendees.CONTENT_URI to contentValuesOf("email" to "b@example.com")
        )

        val expected = entity(
            ContentValues(),
            Attendees.CONTENT_URI to contentValuesOf("email" to "a@example.com"),
            Attendees.CONTENT_URI to contentValuesOf("email" to "c@example.com")
        )

        shouldThrow<AssertionError> { actual shouldBe expected }
    }

    @Test
    fun `Entity with sub-values of different URIs in different order are equal`() {
        val actual = entity(
            ContentValues(),
            Attendees.CONTENT_URI to contentValuesOf("email" to "a@example.com"),
            Reminders.CONTENT_URI to contentValuesOf("minutes" to 15)
        )

        val expected = entity(
            ContentValues(),
            Reminders.CONTENT_URI to contentValuesOf("minutes" to 15),
            Attendees.CONTENT_URI to contentValuesOf("email" to "a@example.com")
        )

        actual shouldBe expected
    }

    @Test
    fun `Entity with sub-values of same URI in different order are not equal`() {
        val actual = entity(
            ContentValues(),
            Attendees.CONTENT_URI to contentValuesOf("email" to "a@example.com"),
            Attendees.CONTENT_URI to contentValuesOf("email" to "b@example.com")
        )

        val expected = entity(
            ContentValues(),
            Attendees.CONTENT_URI to contentValuesOf("email" to "b@example.com"),
            Attendees.CONTENT_URI to contentValuesOf("email" to "a@example.com")
        )

        shouldThrow<AssertionError> { actual shouldBe expected }
    }


    // MainItemAndExceptionsEq

    @Test
    fun `MainItemAndExceptions with calendar exceptions in different order are equal`() {
        val ex1 = entity(contentValuesOf(Events.ORIGINAL_INSTANCE_TIME to 1L))
        val ex2 = entity(contentValuesOf(Events.ORIGINAL_INSTANCE_TIME to 2L))

        val actual = MainItemAndExceptions(entity(ContentValues()), listOf(ex1, ex2))

        actual shouldBe MainItemAndExceptions(entity(ContentValues()), listOf(ex2, ex1))
    }

    @Test
    fun `MainItemAndExceptions with task exceptions in different order are equal`() {
        val ex1 = entity(contentValuesOf(Tasks.ORIGINAL_INSTANCE_TIME to 1L))
        val ex2 = entity(contentValuesOf(Tasks.ORIGINAL_INSTANCE_TIME to 2L))

        val actual = MainItemAndExceptions(entity(ContentValues()), listOf(ex1, ex2))

        actual shouldBe MainItemAndExceptions(entity(ContentValues()), listOf(ex2, ex1))
    }

    @Test
    fun `MainItemAndExceptions with jtx exceptions in different order are equal`() {
        val ex1 = entity(contentValuesOf(JtxICalObject.RECURID to "20260101T100000Z"))
        val ex2 = entity(contentValuesOf(JtxICalObject.RECURID to "20260102T100000Z"))

        val actual = MainItemAndExceptions(entity(ContentValues()), listOf(ex1, ex2))

        actual shouldBe MainItemAndExceptions(entity(ContentValues()), listOf(ex2, ex1))
    }

    @Test
    fun `MainItemAndExceptions with exceptions without key are compared in order`() {
        val exceptions = listOf(entity(contentValuesOf("a" to 1)), entity(contentValuesOf("a" to 2)))

        val actual = MainItemAndExceptions(entity(ContentValues()), exceptions)

        actual shouldBe MainItemAndExceptions(
            entity(ContentValues()),
            listOf(entity(contentValuesOf("a" to 1L)), entity(contentValuesOf("a" to 2L)))
        )
    }

    @Test
    fun `MainItemAndExceptions with different exception are not equal`() {
        val actual = MainItemAndExceptions(entity(ContentValues()), listOf(entity(contentValuesOf("a" to 1))))

        val expected = MainItemAndExceptions(entity(ContentValues()), listOf(entity(contentValuesOf("a" to 2))))

        shouldThrow<AssertionError> { actual shouldBe expected }
    }

    @Test
    fun `MainItemAndExceptions with different number of exceptions are not equal`() {
        val actual = MainItemAndExceptions(entity(ContentValues()), listOf(entity(contentValuesOf("a" to 1))))

        val expected = MainItemAndExceptions(entity(ContentValues()), emptyList())

        shouldThrow<AssertionError> { actual shouldBe expected }
    }


    // helpers

    private fun entity(values: ContentValues, vararg subValues: Pair<Uri, ContentValues>) =
        Entity(values).apply {
            for ((uri, subValue) in subValues)
                addSubValue(uri, subValue)
        }

}
