/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.mapping.jtx.builder

import android.content.ContentValues
import android.content.Entity
import androidx.core.content.contentValuesOf
import at.bitfire.synctools.icalendar.plusAssign
import at.bitfire.synctools.test.shouldMatchIgnoringExtraFields
import at.techbee.jtx.JtxContract
import io.kotest.matchers.shouldBe
import net.fortuna.ical4j.model.component.VToDo
import net.fortuna.ical4j.model.property.Clazz
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ClassificationBuilderTest {

    private val builder = ClassificationBuilder()

    @Test
    fun `No CLASS`() {
        val output = Entity(ContentValues())
        val task = VToDo()

        builder.build(from = task, main = task, to = output)

        output.entityValues shouldMatchIgnoringExtraFields contentValuesOf(
            JtxContract.JtxICalObject.CLASSIFICATION to null
        )
    }

    @Test
    fun `CLASS has text`() {
        val output = Entity(ContentValues())
        val task = VToDo().apply {
            this += Clazz("TOP-SECRET")
        }

        builder.build(from = task, main = task, to = output)

        output.entityValues.get(JtxContract.JtxICalObject.CLASSIFICATION) shouldBe "TOP-SECRET"
    }
}
