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
import net.fortuna.ical4j.model.property.Contact
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ContactHandlerTest {

    private val handler = ContactHandler()

    @Test
    fun `No CONTACT`() {
        val input = Entity(ContentValues())
        val output = VToDo()

        handler.process(from = input, main = input, to = output)

        output.contact.shouldBeNull()
    }

    @Test
    fun `CONTACT with value`() {
        val input = Entity(contentValuesOf(JtxContract.JtxICalObject.CONTACT to "John Doe <john@example.com>"))
        val output = VToDo()

        handler.process(from = input, main = input, to = output)

        output.contact shouldBe Contact("John Doe <john@example.com>")
    }
}
