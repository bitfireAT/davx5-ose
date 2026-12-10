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
import net.fortuna.ical4j.model.property.PercentComplete
import org.dmfs.tasks.contract.TaskContract.Tasks
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class PercentCompleteHandlerTest {

    private val handler = PercentCompleteHandler()


    @Test
    fun `No PERCENT_COMPLETE leaves percentComplete null`() {
        val input = Entity(ContentValues())
        val task = VToDo()

        handler.process(from = input, main = input, to = task)

        task.percentComplete.shouldBeNull()
    }

    @Test
    fun `PERCENT_COMPLETE 0 is mapped correctly`() {
        val input = Entity(contentValuesOf(Tasks.PERCENT_COMPLETE to 0))
        val task = VToDo()

        handler.process(from = input, main = input, to = task)

        task.percentComplete shouldBe PercentComplete(0)
    }

    @Test
    fun `PERCENT_COMPLETE 100 is mapped correctly`() {
        val input = Entity(contentValuesOf(Tasks.PERCENT_COMPLETE to 100))
        val task = VToDo()

        handler.process(from = input, main = input, to = task)

        task.percentComplete shouldBe PercentComplete(100)
    }
}
