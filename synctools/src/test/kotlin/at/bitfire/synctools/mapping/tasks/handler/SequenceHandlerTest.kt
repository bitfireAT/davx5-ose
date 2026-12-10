/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.mapping.tasks.handler

import android.content.ContentValues
import android.content.Entity
import androidx.core.content.contentValuesOf
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import net.fortuna.ical4j.model.component.VToDo
import org.dmfs.tasks.contract.TaskContract.Tasks
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SequenceHandlerTest {

    private val handler = SequenceHandler()


    @Test
    fun `No sequence`() {
        val input = Entity(ContentValues())
        val task = VToDo()

        handler.process(from = input, main = input, to = task)

        task.sequence.shouldBeNull()
    }

    @Test
    fun `Sequence is 0`() {
        val input = Entity(contentValuesOf(Tasks.SYNC_VERSION to 0))
        val task = VToDo()

        handler.process(from = input, main = input, to = task)

        task.sequence?.sequenceNo shouldBe 0
    }

    @Test
    fun `Sequence is positive`() {
        val input = Entity(contentValuesOf(Tasks.SYNC_VERSION to 3))
        val task = VToDo()

        handler.process(from = input, main = input, to = task)

        task.sequence?.sequenceNo shouldBe 3
    }
}
