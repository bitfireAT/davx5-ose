/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.mapping.tasks.builder

import android.content.ContentValues
import android.content.Entity
import androidx.core.content.contentValuesOf
import at.bitfire.synctools.icalendar.Css3Color
import at.bitfire.synctools.mapping.tasks.VToDoUtil.build
import at.bitfire.synctools.test.shouldMatch
import net.fortuna.ical4j.model.ParameterList
import net.fortuna.ical4j.model.component.VToDo
import net.fortuna.ical4j.model.property.Color
import org.dmfs.tasks.contract.TaskContract.Tasks
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ColorBuilderTest {

    private val builder = ColorBuilder()


    @Test
    fun `No COLOR`() {
        val result = Entity(ContentValues())
        builder.build(
            from = VToDo(),
            to = result
        )
        result.entityValues shouldMatch contentValuesOf(
            Tasks.TASK_COLOR to null
        )
    }

    @Test
    fun `COLOR is set - css name`() {
        val result = Entity(ContentValues())
        builder.build(
            from = build(Color(ParameterList(), Css3Color.nearestMatch(0xFF112233.toInt()).name)),
            to = result
        )
        result.entityValues shouldMatch contentValuesOf(
            Tasks.TASK_COLOR to Css3Color.nearestMatch(0xFF112233.toInt()).argb
        )
    }

    @Test
    fun `COLOR is set - hex`() {
        val result = Entity(ContentValues())
        builder.build(
            from = build(Color(ParameterList(), "#FF112233")),
            to = result
        )
        result.entityValues shouldMatch contentValuesOf(
            Tasks.TASK_COLOR to 0xFF112233.toInt()
        )
    }

}
