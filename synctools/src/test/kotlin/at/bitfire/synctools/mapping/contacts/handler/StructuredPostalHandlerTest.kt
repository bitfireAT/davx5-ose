/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.mapping.contacts.handler

import android.content.ContentValues
import android.provider.ContactsContract.CommonDataKinds.StructuredPostal
import at.bitfire.synctools.mapping.contacts.Contact
import ezvcard.parameter.AddressType
import io.kotest.assertions.assertSoftly
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class StructuredPostalHandlerTest {

    @Test
    fun `handle() with empty STREET adds no address`() {
        val contact = Contact()
        StructuredPostalHandler.handle(ContentValues().apply {
            putNull(StructuredPostal.STREET)
        }, contact)
        contact.addresses.shouldBeEmpty()
    }


    @Test
    fun `handle() with values sets address parts`() {
        val contact = Contact()
        StructuredPostalHandler.handle(ContentValues().apply {
            put(StructuredPostal.STREET, "Street 1\n(Corner Street 2)")
            put(StructuredPostal.POBOX, "PO Box 123")
            put(StructuredPostal.NEIGHBORHOOD, "Near the park")
            put(StructuredPostal.CITY, "Sampletown")
            put(StructuredPostal.REGION, "Sampleregion")
            put(StructuredPostal.POSTCODE, "ZIP")
            put(StructuredPostal.COUNTRY, "Samplecountry")

            put(StructuredPostal.FORMATTED_ADDRESS, "Full Formatted Address")
        }, contact)
        assertSoftly(contact.addresses[0].property) {
            streetAddresses.toTypedArray() shouldBe arrayOf("Street 1", "(Corner Street 2)")
            poBoxes.toTypedArray() shouldBe arrayOf("PO Box 123")
            extendedAddresses.toTypedArray() shouldBe arrayOf("Near the park")
            poBoxes.toTypedArray() shouldBe arrayOf("PO Box 123")
            localities.toTypedArray() shouldBe arrayOf("Sampletown")
            regions.toTypedArray() shouldBe arrayOf("Sampleregion")
            postalCodes.toTypedArray() shouldBe arrayOf("ZIP")
            countries.toTypedArray() shouldBe arrayOf("Samplecountry")
            label.shouldBeNull()
        }
    }


    @Test
    fun `handle() with TYPE_CUSTOM without label sets no type`() {
        val contact = Contact()
        StructuredPostalHandler.handle(ContentValues().apply {
            put(StructuredPostal.STREET, "Street")
            put(StructuredPostal.TYPE, StructuredPostal.TYPE_CUSTOM)
        }, contact)
        contact.addresses[0].property.types.shouldBeEmpty()
    }

    @Test
    fun `handle() with TYPE_CUSTOM with label sets label`() {
        val contact = Contact()
        StructuredPostalHandler.handle(ContentValues().apply {
            put(StructuredPostal.STREET, "Street")
            put(StructuredPostal.TYPE, StructuredPostal.TYPE_CUSTOM)
            put(StructuredPostal.LABEL, "Label")
        }, contact)
        assertSoftly(contact.addresses[0]) {
            property.types.shouldBeEmpty()
            label shouldBe "Label"
        }
    }

    @Test
    fun `handle() with TYPE_HOME sets HOME type`() {
        val contact = Contact()
        StructuredPostalHandler.handle(ContentValues().apply {
            put(StructuredPostal.STREET, "Street")
            put(StructuredPostal.TYPE, StructuredPostal.TYPE_HOME)
        }, contact)
        contact.addresses[0].property.types.toTypedArray() shouldBe arrayOf(AddressType.HOME)
    }

    @Test
    fun `handle() with TYPE_OTHER sets no type`() {
        val contact = Contact()
        StructuredPostalHandler.handle(ContentValues().apply {
            put(StructuredPostal.STREET, "Street")
            put(StructuredPostal.TYPE, StructuredPostal.TYPE_OTHER)
        }, contact)
        contact.addresses[0].property.types.shouldBeEmpty()
    }

    @Test
    fun `handle() with TYPE_WORK sets WORK type`() {
        val contact = Contact()
        StructuredPostalHandler.handle(ContentValues().apply {
            put(StructuredPostal.STREET, "Street")
            put(StructuredPostal.TYPE, StructuredPostal.TYPE_WORK)
        }, contact)
        contact.addresses[0].property.types.toTypedArray() shouldBe arrayOf(AddressType.WORK)
    }

}