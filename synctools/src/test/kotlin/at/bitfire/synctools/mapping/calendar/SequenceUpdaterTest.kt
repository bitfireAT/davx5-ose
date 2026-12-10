/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.mapping.calendar

import android.content.ContentValues
import android.content.Entity
import android.provider.CalendarContract
import androidx.core.content.contentValuesOf
import at.bitfire.synctools.storage.calendar.EventsContract
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SequenceUpdaterTest {

    private val sequenceUpdater = SequenceUpdater()

    @Test
    fun `increaseSequence() for new event returns 0 and keeps SEQUENCE null`() {
        // In case of newly created events, it doesn't matter whether they're group-scheduled or not.
        val main = Entity(
            ContentValues(
                /* SEQUENCE column has never been set yet and thus is null */
            )
        )
        val result = sequenceUpdater.increaseSequence(main)

        // SEQUENCE column remains null for mapping ...
        main.entityValues.getAsInteger(EventsContract.COLUMN_SEQUENCE).shouldBeNull()
        // ... but SEQUENCE shall be set to 0 after upload
        result shouldBe 0
    }

    @Test
    fun `increaseSequence() for group-scheduled event as organizer increases SEQUENCE`() {
        val main = Entity(
            contentValuesOf(
                EventsContract.COLUMN_SEQUENCE to 1,
                CalendarContract.Events.IS_ORGANIZER to 1
            )
        ).apply {
            addSubValue(
                CalendarContract.Attendees.CONTENT_URI, contentValuesOf(
                    CalendarContract.Attendees.ATTENDEE_EMAIL to "test@example.com"
                )
            )
        }
        val result = sequenceUpdater.increaseSequence(main)
        main.entityValues.getAsInteger(EventsContract.COLUMN_SEQUENCE) shouldBe 2
        result shouldBe 2
    }

    @Test
    fun `increaseSequence() for group-scheduled event not as organizer keeps SEQUENCE`() {
        val main = Entity(
            contentValuesOf(
                EventsContract.COLUMN_SEQUENCE to 1,
                CalendarContract.Events.IS_ORGANIZER to 0
            )
        ).apply {
            addSubValue(
                CalendarContract.Attendees.CONTENT_URI, contentValuesOf(
                    CalendarContract.Attendees.ATTENDEE_EMAIL to "test@example.com"
                )
            )
        }
        val result = sequenceUpdater.increaseSequence(main)
        // SEQUENCE column remains 1 for mapping, ...
        main.entityValues.getAsInteger(EventsContract.COLUMN_SEQUENCE) shouldBe 1
        // ... but don't increase after upload.
        result.shouldBeNull()
    }

    @Test
    fun `increaseSequence() for non-group-scheduled event without SEQUENCE keeps SEQUENCE`() {
        val main = Entity(
            contentValuesOf(
                EventsContract.COLUMN_SEQUENCE to 0
            )
        )
        val result = sequenceUpdater.increaseSequence(main)

        // SEQUENCE column remains 0 for mapping (will be mapped to no SEQUENCE property), ...
        main.entityValues.getAsInteger(EventsContract.COLUMN_SEQUENCE) shouldBe 0
        // ... but don't increase after upload.
        result.shouldBeNull()
    }

    @Test
    fun `increaseSequence() for non-group-scheduled event with SEQUENCE increases SEQUENCE`() {
        val main = Entity(
            contentValuesOf(
                EventsContract.COLUMN_SEQUENCE to 1
            )
        )
        val result = sequenceUpdater.increaseSequence(main)

        // SEQUENCE column is increased to 2 for mapping, ...
        main.entityValues.getAsInteger(EventsContract.COLUMN_SEQUENCE) shouldBe 2
        // ... and increased after upload.
        result shouldBe 2
    }

}