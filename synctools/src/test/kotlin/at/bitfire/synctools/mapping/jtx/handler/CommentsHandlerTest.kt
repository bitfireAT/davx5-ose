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
import net.fortuna.ical4j.model.parameter.AltRep
import net.fortuna.ical4j.model.parameter.Language
import net.fortuna.ical4j.model.parameter.XParameter
import net.fortuna.ical4j.model.property.Comment
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.jvm.optionals.getOrNull

@RunWith(RobolectricTestRunner::class)
class CommentsHandlerTest {

    private val handler = CommentsHandler()

    @Test
    fun `No comment sub-values`() {
        val input = Entity(ContentValues())
        val output = VToDo()

        handler.process(from = input, main = input, to = output)

        output.getProperties<Comment>(Property.COMMENT).shouldBeEmpty()
    }

    @Test
    fun `Sub-values with a different URI are ignored`() {
        val input = Entity(ContentValues())
        input.addSubValue(
            Uri.parse("content://at.techbee.jtx/other"),
            contentValuesOf(JtxContract.JtxComment.TEXT to "should be ignored")
        )
        val output = VToDo()

        handler.process(from = input, main = input, to = output)

        output.getProperties<Comment>(Property.COMMENT).shouldBeEmpty()
    }

    @Test
    fun `Single comment with text only`() {
        val input = Entity(ContentValues())
        input.addSubValue(
            JtxContract.JtxComment.CONTENT_URI,
            contentValuesOf(JtxContract.JtxComment.TEXT to "meeting notes")
        )
        val output = VToDo()

        handler.process(from = input, main = input, to = output)

        assertSoftly(output.getProperties<Comment>(Property.COMMENT).shouldBeSingle()) {
            value shouldBe "meeting notes"
            getParameter<AltRep>(Parameter.ALTREP).getOrNull().shouldBeNull()
            getParameter<Language>(Parameter.LANGUAGE).getOrNull().shouldBeNull()
        }
    }

    @Test
    fun `Single comment with ALTREP`() {
        val altRepUri = "https://example.com/comment.txt"
        val input = Entity(ContentValues())
        input.addSubValue(
            JtxContract.JtxComment.CONTENT_URI,
            contentValuesOf(
                JtxContract.JtxComment.TEXT to "see link",
                JtxContract.JtxComment.ALTREP to altRepUri
            )
        )
        val output = VToDo()

        handler.process(from = input, main = input, to = output)

        assertSoftly(output.getProperties<Comment>(Property.COMMENT).shouldBeSingle()) {
            value shouldBe "see link"
            getParameter<AltRep>(Parameter.ALTREP).getOrNull()?.value shouldBe altRepUri
        }
    }

    @Test
    fun `Single comment with LANGUAGE`() {
        val input = Entity(ContentValues())
        input.addSubValue(
            JtxContract.JtxComment.CONTENT_URI,
            contentValuesOf(
                JtxContract.JtxComment.TEXT to "Bemerkung",
                JtxContract.JtxComment.LANGUAGE to "de"
            )
        )
        val output = VToDo()

        handler.process(from = input, main = input, to = output)

        assertSoftly(output.getProperties<Comment>(Property.COMMENT).shouldBeSingle()) {
            value shouldBe "Bemerkung"
            getParameter<Language>(Parameter.LANGUAGE).getOrNull()?.value shouldBe "de"
        }
    }

    @Test
    fun `Single comment with X-parameters in OTHER`() {
        val input = Entity(ContentValues())
        input.addSubValue(
            JtxContract.JtxComment.CONTENT_URI,
            contentValuesOf(
                JtxContract.JtxComment.TEXT to "annotated",
                JtxContract.JtxComment.OTHER to """{"X-CUSTOM":"custom-value"}"""
            )
        )
        val output = VToDo()

        handler.process(from = input, main = input, to = output)

        assertSoftly(output.getProperties<Comment>(Property.COMMENT).shouldBeSingle()) {
            value shouldBe "annotated"
            getParameter<XParameter>("X-CUSTOM").getOrNull()?.value shouldBe "custom-value"
        }
    }

    @Test
    fun `Single comment with all parameters`() {
        val altRepUri = "https://example.com/full-comment.txt"
        val input = Entity(ContentValues())
        input.addSubValue(
            JtxContract.JtxComment.CONTENT_URI,
            contentValuesOf(
                JtxContract.JtxComment.TEXT to "full comment",
                JtxContract.JtxComment.ALTREP to altRepUri,
                JtxContract.JtxComment.LANGUAGE to "en",
                JtxContract.JtxComment.OTHER to """{"X-EXTRA":"extra-value"}"""
            )
        )
        val output = VToDo()

        handler.process(from = input, main = input, to = output)

        assertSoftly(output.getProperties<Comment>(Property.COMMENT).shouldBeSingle()) {
            value shouldBe "full comment"
            getParameter<AltRep>(Parameter.ALTREP).getOrNull()?.value shouldBe altRepUri
            getParameter<Language>(Parameter.LANGUAGE).getOrNull()?.value shouldBe "en"
            getParameter<XParameter>("X-EXTRA").getOrNull()?.value shouldBe "extra-value"
        }
    }

    @Test
    fun `Multiple comments`() {
        val input = Entity(ContentValues())
        input.addSubValue(
            JtxContract.JtxComment.CONTENT_URI,
            contentValuesOf(JtxContract.JtxComment.TEXT to "first")
        )
        input.addSubValue(
            JtxContract.JtxComment.CONTENT_URI,
            contentValuesOf(JtxContract.JtxComment.TEXT to "second")
        )
        val output = VToDo()

        handler.process(from = input, main = input, to = output)

        val comments = output.getProperties<Comment>(Property.COMMENT)
        comments shouldHaveSize 2
        comments[0].value shouldBe "first"
        comments[1].value shouldBe "second"
    }

    @Test
    fun `Comment with missing TEXT is skipped`() {
        val input = Entity(ContentValues())
        input.addSubValue(
            JtxContract.JtxComment.CONTENT_URI,
            contentValuesOf(JtxContract.JtxComment.LANGUAGE to "en")
        )
        val output = VToDo()

        handler.process(from = input, main = input, to = output)

        output.getProperties<Comment>(Property.COMMENT).shouldBeEmpty()
    }
}
