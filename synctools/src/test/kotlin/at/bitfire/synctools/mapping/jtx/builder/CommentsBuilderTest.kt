/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.mapping.jtx.builder

import android.content.ContentValues
import android.content.Entity
import androidx.core.content.contentValuesOf
import at.bitfire.synctools.icalendar.plusAssign
import at.bitfire.synctools.test.shouldMatch
import at.techbee.jtx.JtxContract
import io.kotest.assertions.assertSoftly
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldBeSingle
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.shouldBe
import net.fortuna.ical4j.model.ParameterList
import net.fortuna.ical4j.model.component.VJournal
import net.fortuna.ical4j.model.component.VToDo
import net.fortuna.ical4j.model.parameter.AltRep
import net.fortuna.ical4j.model.parameter.Language
import net.fortuna.ical4j.model.parameter.XParameter
import net.fortuna.ical4j.model.property.Comment
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.net.URI

@RunWith(RobolectricTestRunner::class)
class CommentsBuilderTest {
    private val builder = CommentsBuilder()

    @Test
    fun `no comment`() {
        val output = Entity(ContentValues())
        val journal = VJournal()

        builder.build(from = journal, main = journal, output)

        output.subValues.shouldBeEmpty()
    }

    @Test
    fun `single comment`() {
        val output = Entity(ContentValues())
        val task = VToDo().apply {
            this += Comment(
                ParameterList(
                    listOf(
                        Language("en"),
                        AltRep(URI.create("https://domain.example/comment.txt")),
                        XParameter("X-PARAM", "x-value")
                    )
                ),
                "comment"
            )
        }
        val main = VToDo()

        builder.build(from = task, main = main, output)

        assertSoftly(output.subValues.shouldBeSingle()) {
            uri shouldBe JtxContract.JtxComment.CONTENT_URI
            values shouldMatch contentValuesOf(
                JtxContract.JtxComment.TEXT to "comment",
                JtxContract.JtxComment.ALTREP to "https://domain.example/comment.txt",
                JtxContract.JtxComment.LANGUAGE to "en",
                JtxContract.JtxComment.OTHER to """{"X-PARAM":"x-value"}""",
                JtxContract.JtxComment.ID to 0L
            )
        }
    }

    @Test
    fun `multiple comments`() {
        val output = Entity(ContentValues())
        val task = VToDo().apply {
            this += Comment("one")
            this += Comment("two")
        }

        builder.build(from = task, main = task, output)

        output.subValues shouldHaveSize 2
        assertSoftly(output.subValues[0]) {
            uri shouldBe JtxContract.JtxComment.CONTENT_URI
            values.getAsString(JtxContract.JtxComment.TEXT) shouldBe "one"
        }
        assertSoftly(output.subValues[1]) {
            uri shouldBe JtxContract.JtxComment.CONTENT_URI
            values.getAsString(JtxContract.JtxComment.TEXT) shouldBe "two"
        }
    }
}
