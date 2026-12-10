/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.mapping.jtx.builder

import android.content.ContentValues
import android.content.Entity
import androidx.core.content.contentValuesOf
import at.bitfire.synctools.icalendar.propertyListOf
import at.bitfire.synctools.test.shouldMatchIgnoringExtraFields
import at.techbee.jtx.JtxContract
import io.kotest.matchers.shouldBe
import net.fortuna.ical4j.model.component.VToDo
import net.fortuna.ical4j.model.property.Description
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class DescriptionBuilderTest {

    private val builder = DescriptionBuilder()

    @Test
    fun `No DESCRIPTION`() {
        val output = Entity(ContentValues())
        val toDo = VToDo()

        builder.build(
            from = toDo,
            main = toDo,
            to = output
        )

        output.entityValues shouldMatchIgnoringExtraFields contentValuesOf(
            JtxContract.JtxICalObject.DESCRIPTION to null
        )
    }

    @Test
    fun `DESCRIPTION has text`() {
        val output = Entity(ContentValues())
        val toDo = VToDo(propertyListOf(Description("text")))
        val main = VToDo()

        builder.build(
            from = toDo,
            main = main,
            to = output
        )

        output.entityValues.get(JtxContract.JtxICalObject.DESCRIPTION) shouldBe "text"
    }
}
