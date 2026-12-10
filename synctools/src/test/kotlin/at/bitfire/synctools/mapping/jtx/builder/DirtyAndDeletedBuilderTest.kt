/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.mapping.jtx.builder

import android.content.ContentValues
import android.content.Entity
import androidx.core.content.contentValuesOf
import at.bitfire.synctools.test.shouldMatchIgnoringExtraFields
import at.techbee.jtx.JtxContract
import net.fortuna.ical4j.model.component.VJournal
import net.fortuna.ical4j.model.component.VToDo
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class DirtyAndDeletedBuilderTest {

    private val builder = DirtyAndDeletedBuilder()

    @Test
    fun `DIRTY and DELETED for VJournal`() {
        val output = Entity(ContentValues())
        val journal = VJournal()

        builder.build(from = journal, main = journal, output)

        output.entityValues shouldMatchIgnoringExtraFields contentValuesOf(
            JtxContract.JtxICalObject.DIRTY to false,
            JtxContract.JtxICalObject.DELETED to false
        )
    }

    @Test
    fun `DIRTY and DELETED for VToDo`() {
        val output = Entity(ContentValues())
        val task = VToDo()

        builder.build(from = task, main = task, output)

        output.entityValues shouldMatchIgnoringExtraFields contentValuesOf(
            JtxContract.JtxICalObject.DIRTY to false,
            JtxContract.JtxICalObject.DELETED to false
        )
    }
}
