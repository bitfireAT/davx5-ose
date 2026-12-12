/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.mapping.calendar.handler

import android.content.ContentValues
import android.content.Entity
import androidx.core.content.contentValuesOf
import at.bitfire.synctools.storage.calendar.EventsContract
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import net.fortuna.ical4j.model.component.VEvent
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SequenceHandlerTest {

    private val handler = SequenceHandler()

    @Test
    fun `No sequence`() {
        val result = VEvent()
        val entity = Entity(ContentValues())

        handler.process(entity, entity, result)

        result.sequence.shouldBeNull()
    }

    @Test
    fun `Sequence is 0`() {
        val entity = Entity(contentValuesOf(
            EventsContract.COLUMN_SEQUENCE to 0
        ))
        val result = VEvent()

        handler.process(entity, entity, result)

        result.sequence.shouldBeNull()
    }

    @Test
    fun `Sequence is 1`() {
        val entity = Entity(contentValuesOf(
            EventsContract.COLUMN_SEQUENCE to 1
        ))
        val result = VEvent()

        handler.process(entity, entity, result)

        result.sequence?.sequenceNo shouldBe 1
    }

}