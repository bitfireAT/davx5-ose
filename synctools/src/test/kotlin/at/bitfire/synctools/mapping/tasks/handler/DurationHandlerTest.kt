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
import net.fortuna.ical4j.model.property.Duration
import org.dmfs.tasks.contract.TaskContract.Tasks
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class DurationHandlerTest {

    private val handler = DurationHandler()


    @Test
    fun `No DURATION leaves duration null`() {
        val input = Entity(ContentValues())
        val task = VToDo()

        handler.process(from = input, main = input, to = task)

        task.duration.shouldBeNull()
    }

    @Test
    fun `DURATION PT1H is mapped correctly`() {
        val input = Entity(contentValuesOf(Tasks.DURATION to "PT1H"))
        val task = VToDo()

        handler.process(from = input, main = input, to = task)

        task.duration shouldBe Duration("PT1H")
    }

    @Test
    fun `DURATION P1D is mapped correctly`() {
        val input = Entity(contentValuesOf(Tasks.DURATION to "P1D"))
        val task = VToDo()

        handler.process(from = input, main = input, to = task)

        task.duration shouldBe Duration("P1D")
    }
}
