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
import net.fortuna.ical4j.model.property.Summary
import org.dmfs.tasks.contract.TaskContract.Tasks
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class TitleBuilderTest {

    private val builder = TitleBuilder()

    @Test
    fun `No SUMMARY`() {
        val result = Entity(ContentValues())
        builder.build(
            from = VToDo(),
            to = result
        )
        assertSoftly(result.entityValues) {
            containsKey(Tasks.TITLE) shouldBe true
            get(Tasks.TITLE).shouldBeNull()
        }
    }

    @Test
    fun `SUMMARY is blank`() {
        val result = Entity(ContentValues())
        builder.build(
            from = VToDoUtil.build(Summary("")),
            to = result
        )
        assertSoftly(result.entityValues) {
            containsKey(Tasks.TITLE) shouldBe true
            get(Tasks.TITLE).shouldBeNull()
        }
    }

    @Test
    fun `SUMMARY is text`() {
        val result = Entity(ContentValues())
        builder.build(
            from = VToDoUtil.build(Summary("Task Summary")),
            to = result
        )
        result.entityValues.getAsString(Tasks.TITLE) shouldBe "Task Summary"
    }

}
