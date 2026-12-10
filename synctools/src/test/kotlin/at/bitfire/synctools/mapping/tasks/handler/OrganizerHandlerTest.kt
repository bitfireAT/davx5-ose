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
import net.fortuna.ical4j.model.property.Organizer
import org.dmfs.tasks.contract.TaskContract.Tasks
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class OrganizerHandlerTest {

    private val handler = OrganizerHandler()


    @Test
    fun `No ORGANIZER`() {
        val input = Entity(ContentValues())
        val task = VToDo()

        handler.process(from = input, main = input, to = task)

        task.organizer.shouldBeNull()
    }

    @Test
    fun `ORGANIZER is email address`() {
        val input = Entity(contentValuesOf(Tasks.ORGANIZER to "organizer@example.com"))
        val task = VToDo()

        handler.process(from = input, main = input, to = task)

        task.organizer shouldBe Organizer("mailto:organizer@example.com")
    }
}
