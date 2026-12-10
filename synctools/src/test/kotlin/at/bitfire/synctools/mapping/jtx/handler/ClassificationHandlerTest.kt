/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.mapping.jtx.handler

import android.content.ContentValues
import android.content.Entity
import androidx.core.content.contentValuesOf
import at.techbee.jtx.JtxContract
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import net.fortuna.ical4j.model.component.VToDo
import net.fortuna.ical4j.model.property.Clazz
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ClassificationHandlerTest {

    private val handler = ClassificationHandler()

    @Test
    fun `No CLASSIFICATION`() {
        val input = Entity(ContentValues())
        val output = VToDo()

        handler.process(from = input, main = input, to = output)

        output.classification.shouldBeNull()
    }

    @Test
    fun `CLASSIFICATION with value`() {
        val input = Entity(contentValuesOf(JtxContract.JtxICalObject.CLASSIFICATION to "PUBLIC"))
        val output = VToDo()

        handler.process(from = input, main = input, to = output)

        output.classification shouldBe Clazz("PUBLIC")
    }
}
