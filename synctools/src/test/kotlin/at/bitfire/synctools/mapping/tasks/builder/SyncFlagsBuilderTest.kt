/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.mapping.tasks.builder

import android.content.ContentValues
import android.content.Entity
import androidx.core.content.contentValuesOf
import at.bitfire.synctools.storage.tasks.DmfsTasksContract.COLUMN_FLAGS
import at.bitfire.synctools.test.shouldMatch
import net.fortuna.ical4j.model.component.VToDo
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SyncFlagsBuilderTest {

    @Test
    fun `Flags set to 123`() {
        val result = Entity(ContentValues())
        SyncFlagsBuilder(123).build(
            from = VToDo(),
            to = result
        )
        result.entityValues shouldMatch contentValuesOf(
            COLUMN_FLAGS to 123
        )
    }

}
