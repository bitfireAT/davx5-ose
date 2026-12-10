/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.mapping.jtx.handler

import android.content.ContentValues
import android.content.Entity
import android.net.Uri
import androidx.core.content.contentValuesOf
import at.techbee.jtx.JtxContract
import io.kotest.assertions.assertSoftly
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldBeSingle
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import net.fortuna.ical4j.model.Parameter
import net.fortuna.ical4j.model.Property
import net.fortuna.ical4j.model.component.VToDo
import net.fortuna.ical4j.model.parameter.RelType
import net.fortuna.ical4j.model.parameter.XParameter
import net.fortuna.ical4j.model.property.RelatedTo
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.jvm.optionals.getOrNull

@RunWith(RobolectricTestRunner::class)
class RelatedToHandlerTest {

    private val handler = RelatedToHandler()

    @Test
    fun `No related-to sub-values`() {
        val input = Entity(ContentValues())
        val output = VToDo()

        handler.process(from = input, main = input, to = output)

        output.getProperties<RelatedTo>(Property.RELATED_TO).shouldBeEmpty()
    }

    @Test
    fun `Sub-values with a different URI are ignored`() {
        val input = Entity(ContentValues())
        input.addSubValue(
            Uri.parse("content://at.techbee.jtx/other"),
            contentValuesOf(
                JtxContract.JtxRelatedto.TEXT to "uid-1",
                JtxContract.JtxRelatedto.RELTYPE to JtxContract.JtxRelatedto.Reltype.PARENT.name
            )
        )
        val output = VToDo()

        handler.process(from = input, main = input, to = output)

        output.getProperties<RelatedTo>(Property.RELATED_TO).shouldBeEmpty()
    }

    @Test
    fun `Single related-to`() {
        val input = Entity(ContentValues())
        input.addSubValue(
            JtxContract.JtxRelatedto.CONTENT_URI,
            contentValuesOf(
                JtxContract.JtxRelatedto.TEXT to "uid-1",
                JtxContract.JtxRelatedto.RELTYPE to JtxContract.JtxRelatedto.Reltype.PARENT.name
            )
        )
        val output = VToDo()

        handler.process(from = input, main = input, to = output)

        assertSoftly(output.getProperties<RelatedTo>(Property.RELATED_TO).shouldBeSingle()) {
            value shouldBe "uid-1"
            getParameter<RelType>(Parameter.RELTYPE).getOrNull() shouldBe RelType.PARENT
        }
    }

    @Test
    fun `Multiple related-to`() {
        val input = Entity(ContentValues())
        input.addSubValue(
            JtxContract.JtxRelatedto.CONTENT_URI,
            contentValuesOf(
                JtxContract.JtxRelatedto.TEXT to "uid-1",
                JtxContract.JtxRelatedto.RELTYPE to JtxContract.JtxRelatedto.Reltype.CHILD.name
            )
        )
        input.addSubValue(
            JtxContract.JtxRelatedto.CONTENT_URI,
            contentValuesOf(
                JtxContract.JtxRelatedto.TEXT to "uid-2",
                JtxContract.JtxRelatedto.RELTYPE to JtxContract.JtxRelatedto.Reltype.SIBLING.name
            )
        )
        val output = VToDo()

        handler.process(from = input, main = input, to = output)

        val relatedTo = output.getProperties<RelatedTo>(Property.RELATED_TO)
        relatedTo shouldHaveSize 2
        assertSoftly(relatedTo[0]) {
            value shouldBe "uid-1"
            getParameter<RelType>(Parameter.RELTYPE).getOrNull() shouldBe RelType.CHILD
        }
        assertSoftly(relatedTo[1]) {
            value shouldBe "uid-2"
            getParameter<RelType>(Parameter.RELTYPE).getOrNull() shouldBe RelType.SIBLING
        }
    }

    @Test
    fun `Related-to with X-parameters in OTHER`() {
        val input = Entity(ContentValues())
        input.addSubValue(
            JtxContract.JtxRelatedto.CONTENT_URI,
            contentValuesOf(
                JtxContract.JtxRelatedto.TEXT to "uid-1",
                JtxContract.JtxRelatedto.RELTYPE to JtxContract.JtxRelatedto.Reltype.PARENT.name,
                JtxContract.JtxRelatedto.OTHER to """{"X-CUSTOM":"custom-value"}"""
            )
        )
        val output = VToDo()

        handler.process(from = input, main = input, to = output)

        assertSoftly(output.getProperties<RelatedTo>(Property.RELATED_TO).shouldBeSingle()) {
            value shouldBe "uid-1"
            getParameter<XParameter>("X-CUSTOM").getOrNull()?.value shouldBe "custom-value"
        }
    }

    @Test
    fun `Related-to without TEXT is mapped`() {
        val input = Entity(ContentValues())
        input.addSubValue(
            JtxContract.JtxRelatedto.CONTENT_URI,
            contentValuesOf(JtxContract.JtxRelatedto.RELTYPE to JtxContract.JtxRelatedto.Reltype.PARENT.name)
        )
        val output = VToDo()

        handler.process(from = input, main = input, to = output)

        assertSoftly(output.getProperties<RelatedTo>(Property.RELATED_TO).shouldBeSingle()) {
            value.shouldBeNull()
            getParameter<RelType>(Parameter.RELTYPE).getOrNull() shouldBe RelType.PARENT
        }
    }

    @Test
    fun `Related-to without RELTYPE is skipped`() {
        val input = Entity(ContentValues())
        input.addSubValue(
            JtxContract.JtxRelatedto.CONTENT_URI,
            contentValuesOf(JtxContract.JtxRelatedto.TEXT to "uid-1")
        )
        val output = VToDo()

        handler.process(from = input, main = input, to = output)

        output.getProperties<RelatedTo>(Property.RELATED_TO).shouldBeEmpty()
    }

    @Test
    fun `Related-to with unsupported RELTYPE is skipped`() {
        val input = Entity(ContentValues())
        input.addSubValue(
            JtxContract.JtxRelatedto.CONTENT_URI,
            contentValuesOf(
                JtxContract.JtxRelatedto.TEXT to "uid-1",
                JtxContract.JtxRelatedto.RELTYPE to "unsupported"
            )
        )
        val output = VToDo()

        handler.process(from = input, main = input, to = output)

        output.getProperties<RelatedTo>(Property.RELATED_TO).shouldBeEmpty()
    }
}
