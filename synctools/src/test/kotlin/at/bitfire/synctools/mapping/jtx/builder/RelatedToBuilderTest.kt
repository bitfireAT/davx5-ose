/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.mapping.jtx.builder

import android.content.ContentValues
import android.content.Entity
import androidx.core.content.contentValuesOf
import at.bitfire.parameterListOf
import at.bitfire.synctools.icalendar.propertyListOf
import at.bitfire.synctools.test.shouldMatch
import at.techbee.jtx.JtxContract
import io.kotest.assertions.assertSoftly
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldBeSingle
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.shouldBe
import net.fortuna.ical4j.model.component.VToDo
import net.fortuna.ical4j.model.parameter.RelType
import net.fortuna.ical4j.model.parameter.XParameter
import net.fortuna.ical4j.model.property.RelatedTo
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class RelatedToBuilderTest {

    private val builder = RelatedToBuilder()

    @Test
    fun `No RELATED-TO`() {
        val task = VToDo()
        val output = Entity(ContentValues())

        builder.build(from = task, main = task, to = output)

        output.entityValues.isEmpty shouldBe true
        output.subValues.shouldBeEmpty()
    }

    @Test
    fun `single RELATED-TO`() {
        val task = VToDo(
            propertyListOf(
                RelatedTo(parameterListOf(RelType.SIBLING, XParameter("key", "value")), "uid-1")
            )
        )
        val main = VToDo()
        val output = Entity(ContentValues())

        builder.build(from = task, main = main, to = output)

        output.entityValues.isEmpty shouldBe true
        assertSoftly(output.subValues.shouldBeSingle()) {
            uri shouldBe JtxContract.JtxRelatedto.CONTENT_URI
            values shouldMatch contentValuesOf(
                JtxContract.JtxRelatedto.TEXT to "uid-1",
                JtxContract.JtxRelatedto.RELTYPE to "SIBLING",
                JtxContract.JtxRelatedto.OTHER to """{"key":"value"}"""
            )
        }
    }

    @Test
    fun `multiple RELATED-TO`() {
        val task = VToDo(
            propertyListOf(
                RelatedTo(parameterListOf(RelType.SIBLING), "uid-1"),
                RelatedTo(parameterListOf(RelType.CHILD), "uid-2"),
            )
        )
        val main = VToDo()
        val output = Entity(ContentValues())

        builder.build(from = task, main = main, to = output)

        output.entityValues.isEmpty shouldBe true
        output.subValues shouldHaveSize 2
        assertSoftly(output.subValues.first { it.values.getAsString(JtxContract.JtxRelatedto.TEXT) == "uid-1" }) {
            uri shouldBe JtxContract.JtxRelatedto.CONTENT_URI
            values shouldMatch contentValuesOf(
                JtxContract.JtxRelatedto.TEXT to "uid-1",
                JtxContract.JtxRelatedto.RELTYPE to "SIBLING",
                JtxContract.JtxRelatedto.OTHER to null
            )
        }
        assertSoftly(output.subValues.first { it.values.getAsString(JtxContract.JtxRelatedto.TEXT) == "uid-2" }) {
            uri shouldBe JtxContract.JtxRelatedto.CONTENT_URI
            values shouldMatch contentValuesOf(
                JtxContract.JtxRelatedto.TEXT to "uid-2",
                JtxContract.JtxRelatedto.RELTYPE to "CHILD",
                JtxContract.JtxRelatedto.OTHER to null
            )
        }
    }

    @Test
    fun `missing RELTYPE parameter will use PARENT value`() {
        val task = VToDo(propertyListOf(RelatedTo("uid-1")))
        val output = Entity(ContentValues())

        builder.build(from = task, main = task, to = output)

        output.subValues.first().values shouldMatch contentValuesOf(
            JtxContract.JtxRelatedto.TEXT to "uid-1",
            JtxContract.JtxRelatedto.RELTYPE to "PARENT",
            JtxContract.JtxRelatedto.OTHER to null
        )
    }
}
