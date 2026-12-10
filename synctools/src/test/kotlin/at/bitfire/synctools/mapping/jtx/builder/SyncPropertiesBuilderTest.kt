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
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SyncPropertiesBuilderTest {

    @Test
    fun `build() sets sync properties`() {
        val builder = SyncPropertiesBuilder(
            fileName = "filename",
            eTag = "etag",
            scheduleTag = "scheduletag",
            flags = 0
        )
        val output = Entity(ContentValues())
        val journal = VJournal()

        builder.build(from = journal, main = journal, output)

        output.entityValues shouldMatchIgnoringExtraFields contentValuesOf(
            JtxContract.JtxICalObject.FILENAME to "filename",
            JtxContract.JtxICalObject.ETAG to "etag",
            JtxContract.JtxICalObject.SCHEDULETAG to "scheduletag",
            JtxContract.JtxICalObject.FLAGS to 0
        )
    }
}
