/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.mapping.contacts

import android.content.ContentValues
import android.net.Uri
import android.provider.ContactsContract.CommonDataKinds.Im
import android.provider.ContactsContract.CommonDataKinds.Phone
import at.bitfire.synctools.mapping.contacts.builder.DataRowBuilder
import at.bitfire.synctools.mapping.contacts.builder.ImBuilder
import at.bitfire.synctools.mapping.contacts.builder.OrganizationBuilder
import at.bitfire.synctools.mapping.contacts.builder.PhoneBuilder
import at.bitfire.synctools.mapping.contacts.handler.DataRowHandler
import at.bitfire.synctools.mapping.contacts.handler.ImHandler
import at.bitfire.synctools.mapping.contacts.handler.OrganizationHandler
import at.bitfire.synctools.mapping.contacts.handler.PhoneHandler
import at.bitfire.synctools.vcard.VCardParser
import ezvcard.VCardVersion
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.StringReader
import java.io.StringWriter

/**
 * vCard properties must not change when a contact is stored on the device and uploaded again because of a change
 * in another field.
 */
@RunWith(RobolectricTestRunner::class)
class ContactRoundTripTest {

    // IMPP

    @Test
    fun `IMPP link keeps the part after the hash`() = runTest {
        roundTrip("IMPP:https://signal.me/#eu/abc-DEF_123") shouldContainExactly
                listOf("IMPP:https://signal.me/#eu/abc-DEF_123")
    }

    @Test
    fun `IMPP link keeps encoded characters`() = runTest {
        roundTrip("IMPP:https://example.test/a%2Fb?c=%26#d%2Fe") shouldContainExactly
                listOf("IMPP:https://example.test/a%2Fb?c=%26#d%2Fe")
    }

    @Test
    fun `IMPP address with a hash which is not a link`() = runTest {
        roundTrip("IMPP:irc:%23channel") shouldContainExactly listOf("IMPP:irc:%23channel")
    }

    @Test
    fun `IMPP link with invalid characters entered on the device`() = runTest {
        val result = roundTrip("IMPP:https://example.test/") { values ->
            values.put(Im.DATA, "//example.test/a b")
        }
        result shouldContainExactly listOf("IMPP:https://example.test/a%20b")
    }

    @Test
    fun `IMPP link without protocol entered on the device`() = runTest {
        val result = roundTrip("IMPP:https://example.test/") { values ->
            values.putNull(Im.CUSTOM_PROTOCOL)
        }
        result shouldContainExactly listOf("IMPP://example.test/")
    }


    // ORG

    @Test
    fun `ORG keeps a department with a slash`() = runTest {
        roundTrip("ORG:Company;Sales / Marketing") shouldContainExactly listOf("ORG:Company;Sales / Marketing")
    }

    @Test
    fun `ORG department doesn't become the company`() = runTest {
        roundTrip("ORG:;Department") shouldContainExactly listOf("ORG:;Department")
    }

    @Test
    fun `ORG without company as display name`() {
        val contact = Contact().apply {
            organization = ezvcard.property.Organization().apply { values += listOf("", "Department") }
        }
        ContactWriter(contact, VCardVersion.V4_0, "Test").vCard.formattedName.value shouldBe "Department"

        val empty = Contact(uid = "1").apply {
            organization = ezvcard.property.Organization().apply { values += "" }
        }
        ContactWriter(empty, VCardVersion.V4_0, "Test").vCard.formattedName.value shouldBe "1"
    }


    // TEL

    @Test
    fun `TEL keeps the type textphone`() = runTest {
        roundTrip("TEL;TYPE=textphone:+15550100") shouldContainExactly listOf("TEL;TYPE=textphone:+15550100")
    }

    @Test
    fun `TEL types of the device`() = runTest {
        for ((type, expected) in listOf(Phone.TYPE_TTY_TDD to "textphone", Phone.TYPE_TELEX to "x-telex")) {
            val fromDevice = roundTrip("TEL:+15550100") { values -> values.put(Phone.TYPE, type) }
            fromDevice shouldContainExactly listOf("TEL;TYPE=$expected:+15550100")

            var typeOnDevice: Int? = null
            roundTrip(fromDevice.single()) { values -> typeOnDevice = values.getAsInteger(Phone.TYPE) }
            typeOnDevice shouldBe type
        }
    }


    // helpers

    private val mappings: List<Pair<DataRowBuilder.Factory<*>, DataRowHandler>> = listOf(
        ImBuilder.Factory to ImHandler,
        OrganizationBuilder.Factory to OrganizationHandler,
        PhoneBuilder.Factory to PhoneHandler
    )

    /**
     * Maps properties of a vCard 4 to data rows and back to a vCard.
     *
     * @param changeOnDevice    called for every data row
     *
     * @return the resulting properties (without those which are in every vCard)
     */
    private suspend fun roundTrip(
        vararg properties: String,
        changeOnDevice: (ContentValues) -> Unit = {}
    ): List<String> {
        val downloaded = contactOf(*properties)
        val fromDevice = Contact(uid = downloaded.uid, displayName = downloaded.displayName)
        fromDevice.unknownProperties = downloaded.unknownProperties
        for ((builder, handler) in mappings)
            for (row in builder.newInstance(Uri.EMPTY, null, downloaded, false).build()) {
                val values = ContentValues()
                for ((name, value) in row.values)
                    when (value) {
                        null -> values.putNull(name)
                        is Int -> values.put(name, value)
                        else -> values.put(name, value.toString())
                    }
                changeOnDevice(values)
                handler.handle(values, fromDevice)
            }
        return upload(fromDevice)
    }

    private suspend fun contactOf(vararg properties: String): Contact {
        val vCard = listOf("BEGIN:VCARD", "VERSION:4.0", "UID:1", "FN:Sample", *properties, "END:VCARD")
        return ContactReader.fromVCard(VCardParser().parse(StringReader(vCard.joinToString("\r\n")))!!)
    }

    private fun upload(contact: Contact): List<String> {
        val writer = StringWriter()
        ContactWriter(contact, VCardVersion.V4_0, "Test").writeVCard(writer)
        return writer.toString().lines().filter { line ->
            line.isNotEmpty() && line.substringBefore(':') !in
                    arrayOf("BEGIN", "VERSION", "PRODID", "UID", "FN", "N", "REV", "END")
        }
    }

}
