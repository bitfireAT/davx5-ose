/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.mapping.tasks.builder

import android.content.ContentValues
import android.content.Entity
import at.bitfire.synctools.mapping.tasks.VToDoUtil
import io.kotest.assertions.assertSoftly
import io.kotest.matchers.nulls.shouldBeNull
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
        assertSoftly(result.entityValues) {
            containsKey(Tasks.LOCATION) shouldBe true
            get(Tasks.LOCATION).shouldBeNull()
        }
    }

    @Test
    fun `LOCATION is blank`() {
        val result = Entity(ContentValues())
        builder.build(
            from = VToDoUtil.build(Location("")),
            to = result
        )
        assertSoftly(result.entityValues) {
            containsKey(Tasks.LOCATION) shouldBe true
            get(Tasks.LOCATION).shouldBeNull()
        }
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
