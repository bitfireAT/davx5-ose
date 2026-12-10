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
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import net.fortuna.ical4j.model.Parameter
import net.fortuna.ical4j.model.Property
import net.fortuna.ical4j.model.component.CalendarComponent
import net.fortuna.ical4j.model.component.VJournal
import net.fortuna.ical4j.model.component.VToDo
import net.fortuna.ical4j.model.parameter.Cn
import net.fortuna.ical4j.model.parameter.Dir
import net.fortuna.ical4j.model.parameter.Language
import net.fortuna.ical4j.model.parameter.SentBy
import net.fortuna.ical4j.model.parameter.XParameter
import net.fortuna.ical4j.model.property.Organizer
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.net.URI
import kotlin.jvm.optionals.getOrNull

@RunWith(RobolectricTestRunner::class)
class OrganizerHandlerTest {

    private val handler = OrganizerHandler()

    @Test
    fun `No organizer sub-values`() {
        val input = Entity(ContentValues())
        val output = VToDo()

        handler.process(from = input, main = input, to = output)

        output.organizer.shouldBeNull()
    }

    @Test
    fun `Sub-values with a different URI are ignored`() {
        val input = Entity(ContentValues())
        input.addSubValue(
            Uri.parse("content://at.techbee.jtx/other"),
            contentValuesOf(JtxContract.JtxOrganizer.CALADDRESS to "mailto:organizer@domain.example")
        )
        val output = VToDo()

        handler.process(from = input, main = input, to = output)

        output.organizer.shouldBeNull()
    }

    @Test
    fun `Organizer calendar address`() {
        val input = Entity(ContentValues()).apply {
            addOrganizer(JtxContract.JtxOrganizer.CALADDRESS to "mailto:organizer@domain.example")
        }
        val output = VToDo()

        handler.process(from = input, main = input, to = output)

        output.organizer shouldBe Organizer("mailto:organizer@domain.example")
    }

    @Test
    fun `Organizer without calendar address is ignored`() {
        val input = Entity(ContentValues()).apply {
            addOrganizer(JtxContract.JtxOrganizer.CN to "Jane Organizer")
        }
        val output = VToDo()

        handler.process(from = input, main = input, to = output)

        output.organizer.shouldBeNull()
    }

    @Test
    fun `Organizer with empty calendar address is ignored`() {
        val input = Entity(ContentValues()).apply {
            addOrganizer(
                JtxContract.JtxOrganizer.CALADDRESS to "",
                JtxContract.JtxOrganizer.CN to "Jane Organizer"
            )
        }
        val output = VToDo()

        handler.process(from = input, main = input, to = output)

        output.organizer.shouldBeNull()
    }

    @Test
    fun `Organizer with invalid calendar address keeps property without address`() {
        val input = Entity(ContentValues()).apply {
            addOrganizer(
                JtxContract.JtxOrganizer.CALADDRESS to "not a valid uri",
                JtxContract.JtxOrganizer.CN to "Jane Organizer"
            )
        }
        val output = VToDo()

        handler.process(from = input, main = input, to = output)

        assertSoftly(output) {
            organizer?.calAddress.shouldBeNull()
            organizer?.cn?.value shouldBe "Jane Organizer"
        }
    }

    @Test
    fun `VJOURNAL organizer is mapped`() {
        val input = Entity(ContentValues()).apply {
            addOrganizer(JtxContract.JtxOrganizer.CALADDRESS to "mailto:organizer@domain.example")
        }
        val output = VJournal()

        handler.process(from = input, main = input, to = output)

        output.organizer?.calAddress shouldBe URI("mailto:organizer@domain.example")
    }

    @Test
    fun `Single organizer with all known and unknown parameters`() {
        val input = Entity(ContentValues()).apply {
            addOrganizer(
                JtxContract.JtxOrganizer.CALADDRESS to "mailto:organizer@domain.example",
                JtxContract.JtxOrganizer.CN to "Jane Organizer",
                JtxContract.JtxOrganizer.DIR to "ldap://ldap.domain.example/something",
                JtxContract.JtxOrganizer.LANGUAGE to "en-US",
                JtxContract.JtxOrganizer.SENTBY to "mailto:sent-by@domain.example",
                JtxContract.JtxOrganizer.OTHER to """{"X-CUSTOM":"custom-value"}"""
            )
        }
        val output = VToDo()

        handler.process(from = input, main = input, to = output)

        assertSoftly(output.organizer.shouldNotBeNull()) {
            calAddress shouldBe URI("mailto:organizer@domain.example")
            cn?.value shouldBe "Jane Organizer"
            dir?.value shouldBe "ldap://ldap.domain.example/something"
            language?.value shouldBe "en-US"
            sentBy?.value shouldBe "mailto:sent-by@domain.example"
            getParameter<XParameter>("X-CUSTOM")?.getOrNull()?.value shouldBe "custom-value"
        }
    }

    @Test
    fun `Only first organizer row is mapped`() {
        val input = Entity(ContentValues()).apply {
            addOrganizer(JtxContract.JtxOrganizer.CALADDRESS to "mailto:one@domain.example")
            addOrganizer(JtxContract.JtxOrganizer.CALADDRESS to "mailto:two@domain.example")
        }
        val output = VToDo()

        handler.process(from = input, main = input, to = output)

        output.organizer?.calAddress shouldBe URI("mailto:one@domain.example")
    }
}

private fun Entity.addOrganizer(vararg values: Pair<String, Any?>) {
    addSubValue(JtxContract.JtxOrganizer.CONTENT_URI, contentValuesOf(*values))
}

private val CalendarComponent.organizer: Organizer?
    get() = getProperty<Organizer>(Property.ORGANIZER).getOrNull()

private val Organizer.cn: Cn?
    get() = getParameter<Cn>(Parameter.CN).getOrNull()

private val Organizer.dir: Dir?
    get() = getParameter<Dir>(Parameter.DIR).getOrNull()

private val Organizer.language: Language?
    get() = getParameter<Language>(Parameter.LANGUAGE).getOrNull()

private val Organizer.sentBy: SentBy?
    get() = getParameter<SentBy>(Parameter.SENT_BY).getOrNull()
