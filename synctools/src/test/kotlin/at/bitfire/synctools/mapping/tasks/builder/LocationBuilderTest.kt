/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.mapping.tasks.builder

import android.content.ContentValues
import android.content.Entity
import androidx.core.content.contentValuesOf
import at.bitfire.synctools.mapping.tasks.VToDoUtil
import at.bitfire.synctools.test.shouldMatchIgnoringExtraFields
import io.kotest.matchers.shouldBe
import net.fortuna.ical4j.model.component.VToDo
import net.fortuna.ical4j.model.property.Location
import org.dmfs.tasks.contract.TaskContract.Tasks
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class LocationBuilderTest {

    private val builder = LocationBuilder()


    @Test
    fun `No LOCATION`() {
        val result = Entity(ContentValues())

        builder.build(
            from = VToDo(),
            to = result
        )

        result.entityValues shouldMatchIgnoringExtraFields contentValuesOf(Tasks.LOCATION to null)
    }

    @Test
    fun `LOCATION is blank`() {
        val result = Entity(ContentValues())

        builder.build(
            from = VToDoUtil.build(Location("")),
            to = result
        )

        result.entityValues shouldMatchIgnoringExtraFields contentValuesOf(Tasks.LOCATION to null)
    }

    @Test
    fun `LOCATION is text`() {
        val result = Entity(ContentValues())

        builder.build(
            from = VToDoUtil.build(Location("Task Location")),
            to = result
        )

        result.entityValues.getAsString(Tasks.LOCATION) shouldBe "Task Location"
    }

}
