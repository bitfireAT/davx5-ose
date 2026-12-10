/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.mapping.jtx.builder

import android.content.ContentValues
import android.content.Entity
import at.bitfire.synctools.icalendar.plusAssign
import at.techbee.jtx.JtxContract
import io.kotest.assertions.assertSoftly
import io.kotest.matchers.nulls.shouldBeNull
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

        assertSoftly(output.entityValues) {
            containsKey(JtxContract.JtxICalObject.CLASSIFICATION) shouldBe true
            get(JtxContract.JtxICalObject.CLASSIFICATION).shouldBeNull()
        }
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
