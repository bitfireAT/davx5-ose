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
import io.kotest.matchers.shouldBe
import net.fortuna.ical4j.model.Parameter
import net.fortuna.ical4j.model.Property
import net.fortuna.ical4j.model.component.VJournal
import net.fortuna.ical4j.model.component.VToDo
import net.fortuna.ical4j.model.parameter.Language
import net.fortuna.ical4j.model.parameter.XParameter
import net.fortuna.ical4j.model.property.Resources
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.jvm.optionals.getOrNull

@RunWith(RobolectricTestRunner::class)
class ResourcesHandlerTest {

    private val handler = ResourcesHandler()

    @Test
    fun `No resource sub-values`() {
        val input = Entity(ContentValues())
        val output = VToDo()

        handler.process(from = input, main = input, to = output)

        output.getProperties<Resources>(Property.RESOURCES).shouldBeEmpty()
    }

    @Test
    fun `Sub-values with a different URI are ignored`() {
        val input = Entity(ContentValues())
        input.addSubValue(
            Uri.parse("content://at.techbee.jtx/other"),
            contentValuesOf(JtxContract.JtxResource.TEXT to "should be ignored")
        )
        val output = VToDo()

        handler.process(from = input, main = input, to = output)

        output.getProperties<Resources>(Property.RESOURCES).shouldBeEmpty()
    }

    @Test
    fun `Single resource with text only`() {
        val input = Entity(ContentValues())
        input.addSubValue(
            JtxContract.JtxResource.CONTENT_URI,
            contentValuesOf(JtxContract.JtxResource.TEXT to "conference room")
        )
        val output = VToDo()

        handler.process(from = input, main = input, to = output)

        output.getProperties<Resources>(Property.RESOURCES).shouldBeSingle().resources.texts shouldBe setOf("conference room")
    }

    @Test
    fun `Multiple resources`() {
        val input = Entity(ContentValues())
        input.addSubValue(
            JtxContract.JtxResource.CONTENT_URI,
            contentValuesOf(JtxContract.JtxResource.TEXT to "first")
        )
        input.addSubValue(
            JtxContract.JtxResource.CONTENT_URI,
            contentValuesOf(JtxContract.JtxResource.TEXT to "second")
        )
        val output = VToDo()

        handler.process(from = input, main = input, to = output)

        val resources = output.getProperties<Resources>(Property.RESOURCES)
        resources shouldHaveSize 2
        resources[0].resources.texts shouldBe setOf("first")
        resources[1].resources.texts shouldBe setOf("second")
    }

    @Test
    fun `Single resource with LANGUAGE`() {
        val input = Entity(ContentValues())
        input.addSubValue(
            JtxContract.JtxResource.CONTENT_URI,
            contentValuesOf(
                JtxContract.JtxResource.TEXT to "Beamer",
                JtxContract.JtxResource.LANGUAGE to "de"
            )
        )
        val output = VToDo()

        handler.process(from = input, main = input, to = output)

        assertSoftly(output.getProperties<Resources>(Property.RESOURCES).shouldBeSingle()) {
            resources.texts.first() shouldBe "Beamer"
            getParameter<Language>(Parameter.LANGUAGE).getOrNull()?.value shouldBe "de"
        }
    }

    @Test
    fun `Single resource with X-parameters in OTHER`() {
        val input = Entity(ContentValues())
        input.addSubValue(
            JtxContract.JtxResource.CONTENT_URI,
            contentValuesOf(
                JtxContract.JtxResource.TEXT to "annotated",
                JtxContract.JtxResource.OTHER to """{"X-CUSTOM":"custom-value"}"""
            )
        )
        val output = VToDo()

        handler.process(from = input, main = input, to = output)

        assertSoftly(output.getProperties<Resources>(Property.RESOURCES).shouldBeSingle()) {
            resources.texts.first() shouldBe "annotated"
            getParameter<XParameter>("X-CUSTOM").getOrNull()?.value shouldBe "custom-value"
        }
    }

    @Test
    fun `VJOURNAL ignores resource sub-values`() {
        val input = Entity(ContentValues())
        input.addSubValue(
            JtxContract.JtxResource.CONTENT_URI,
            contentValuesOf(JtxContract.JtxResource.TEXT to "conference room")
        )
        val output = VJournal()

        handler.process(from = input, main = input, to = output)

        output.getProperties<Resources>(Property.RESOURCES).shouldBeEmpty()
    }
}
