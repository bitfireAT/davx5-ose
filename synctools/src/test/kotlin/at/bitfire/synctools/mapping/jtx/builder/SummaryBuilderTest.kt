/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.mapping.jtx.builder

import android.content.ContentValues
import android.content.Entity
import at.bitfire.synctools.icalendar.propertyListOf
import at.techbee.jtx.JtxContract
import io.kotest.assertions.assertSoftly
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import net.fortuna.ical4j.model.component.VToDo
import net.fortuna.ical4j.model.property.Summary
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SummaryBuilderTest {

    private val builder = SummaryBuilder()

    @Test
    fun `No SUMMARY`() {
        val task = VToDo()
        val output = Entity(ContentValues())

        builder.build(from = task, main = task, to = output)

        assertSoftly(output.entityValues) {
            containsKey(JtxContract.JtxICalObject.SUMMARY) shouldBe true
            get(JtxContract.JtxICalObject.SUMMARY).shouldBeNull()
        }
    }

    @Test
    fun `SUMMARY has text`() {
        val task = VToDo(propertyListOf(Summary("text")))
        val main = VToDo()
        val output = Entity(ContentValues())

        builder.build(from = task, main = main, to = output)

        output.entityValues.get(JtxContract.JtxICalObject.SUMMARY) shouldBe "text"
    }
}
