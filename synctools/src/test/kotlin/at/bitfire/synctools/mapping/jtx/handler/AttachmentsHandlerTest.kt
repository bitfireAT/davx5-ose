/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.mapping.jtx.handler

import android.content.ContentValues
import android.content.Entity
import androidx.core.content.contentValuesOf
import at.bitfire.parameterListOf
import at.bitfire.synctools.mapping.jtx.FakeAttachmentFetcher
import at.techbee.jtx.JtxContract
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import net.fortuna.ical4j.model.Property
import net.fortuna.ical4j.model.component.VToDo
import net.fortuna.ical4j.model.parameter.FmtType
import net.fortuna.ical4j.model.parameter.XParameter
import net.fortuna.ical4j.model.property.Attach
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.net.URI

@RunWith(RobolectricTestRunner::class)
class AttachmentsHandlerTest {

    private val attachmentFetcher = FakeAttachmentFetcher()
    private val handler = AttachmentsHandler(attachmentFetcher)

    @Test
    fun `no attachment sub-values`() {
        val input = Entity(ContentValues())
        val output = VToDo()

        handler.process(from = input, main = input, to = output)

        output.getProperties<Attach>(Property.ATTACH).shouldBeEmpty()
    }

    @Test
    fun `URI attachment`() {
        val input = Entity(ContentValues()).apply {
            addSubValue(
                JtxContract.JtxAttachment.CONTENT_URI, contentValuesOf(
                    JtxContract.JtxAttachment.URI to "https://domain.example/file.txt",
                    JtxContract.JtxAttachment.FMTTYPE to "text/plain",
                    JtxContract.JtxAttachment.FILENAME to "file.txt",
                    JtxContract.JtxAttachment.OTHER to """{"key":"value"}"""
                )
            )
        }
        val output = VToDo()

        handler.process(from = input, main = input, to = output)

        output.getRequiredProperty<Attach>(Property.ATTACH) shouldBe Attach(
            parameterListOf(
                FmtType("text/plain"),
                XParameter("FILENAME", "file.txt"),
                XParameter("X-LABEL", "file.txt"),
                XParameter("key", "value")
            ),
            URI.create("https://domain.example/file.txt")
        )
    }

    @Test
    fun `binary attachment`() {
        attachmentFetcher.attachmentData = "Binary attachment data".toByteArray()
        val input = Entity(ContentValues()).apply {
            addSubValue(
                JtxContract.JtxAttachment.CONTENT_URI, contentValuesOf(
                    JtxContract.JtxAttachment.ID to 2L,
                    JtxContract.JtxAttachment.URI to "content://fakedata",
                    JtxContract.JtxAttachment.FMTTYPE to "text/plain",
                    JtxContract.JtxAttachment.FILENAME to "file.txt"
                )
            )
        }
        val output = VToDo()

        handler.process(from = input, main = input, to = output)

        output.getRequiredProperty<Attach>(Property.ATTACH).toString() shouldBe "ATTACH;ENCODING=BASE64;VALUE=BINARY;FMTTYPE=text/plain;FILENAME=file.txt;X-LABEL=file.txt:" +
                "QmluYXJ5IGF0dGFjaG1lbnQgZGF0YQ==\r\n"
        attachmentFetcher.lastAttachmentId shouldBe 2L
    }

    @Test
    fun `binary attachment that can't be fetched should be skipped`() {
        attachmentFetcher.attachmentData = null
        val input = Entity(ContentValues()).apply {
            addSubValue(
                JtxContract.JtxAttachment.CONTENT_URI,
                contentValuesOf(
                    JtxContract.JtxAttachment.ID to 42L,
                    JtxContract.JtxAttachment.URI to "content://fakedata/failing"
                )
            )
        }
        val output = VToDo()

        handler.process(from = input, main = input, to = output)

        output.getProperties<Attach>(Property.ATTACH).shouldBeEmpty()
        attachmentFetcher.lastAttachmentId shouldBe 42L
    }

    @Test
    fun `attachment with invalid URI should be skipped`() {
        val input = Entity(ContentValues()).apply {
            addSubValue(
                JtxContract.JtxAttachment.CONTENT_URI,
                contentValuesOf(
                    JtxContract.JtxAttachment.URI to "invalid uri"
                )
            )
        }
        val output = VToDo()

        handler.process(from = input, main = input, to = output)

        output.getProperties<Attach>(Property.ATTACH).shouldBeEmpty()
    }
}
