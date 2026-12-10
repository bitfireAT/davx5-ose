/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.mapping.jtx.builder

import android.content.ContentValues
import android.content.Entity
import at.techbee.jtx.JtxContract
import io.kotest.assertions.assertSoftly
import io.kotest.matchers.shouldBe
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

        assertSoftly(output.entityValues) {
            get(JtxContract.JtxICalObject.FILENAME) shouldBe "filename"
            get(JtxContract.JtxICalObject.ETAG) shouldBe "etag"
            get(JtxContract.JtxICalObject.SCHEDULETAG) shouldBe "scheduletag"
            get(JtxContract.JtxICalObject.FLAGS) shouldBe 0
        }
    }
}
