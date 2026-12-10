/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.mapping.contacts.handler

import android.content.ContentValues
import android.provider.ContactsContract.CommonDataKinds.Phone
import at.bitfire.synctools.mapping.contacts.Contact
import at.bitfire.synctools.vcard.property.CustomType
import ezvcard.parameter.TelephoneType
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldBeSingle
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class PhoneHandlerTest {

    @Test
    fun `handle() with IS_PRIMARY=0 sets no pref`() {
        val contact = Contact()
        PhoneHandler.handle(ContentValues().apply {
            put(Phone.NUMBER, "+1 555 12345")
            put(Phone.IS_PRIMARY, 0)
        }, contact)
        contact.phoneNumbers[0].property.pref.shouldBeNull()
    }

    @Test
    fun `handle() with IS_PRIMARY=1 sets pref`() {
        val contact = Contact()
        PhoneHandler.handle(ContentValues().apply {
            put(Phone.NUMBER, "+1 555 12345")
            put(Phone.IS_PRIMARY, 1)
        }, contact)
        contact.phoneNumbers[0].property.pref shouldBe 1
    }


    @Test
    fun `handle() with empty NUMBER adds no phone number`() {
        val contact = Contact()
        PhoneHandler.handle(ContentValues().apply {
            putNull(Phone.NUMBER)
        }, contact)
        contact.phoneNumbers.shouldBeEmpty()
    }

    @Test
    fun `handle() with NUMBER adds phone number`() {
        val contact = Contact()
        PhoneHandler.handle(ContentValues().apply {
            put(Phone.NUMBER, "+1 555 12345")
        }, contact)
        contact.phoneNumbers.shouldBeSingle().property.text shouldBe "+1 555 12345"

    }


    @Test
    fun `handle() with TYPE_ASSISTANT sets ASSISTANT type`() {
        val contact = Contact()
        PhoneHandler.handle(ContentValues().apply {
            put(Phone.NUMBER, "+1 555 12345")
            put(Phone.TYPE, Phone.TYPE_ASSISTANT)
        }, contact)
        contact.phoneNumbers[0].property.types.toTypedArray() shouldBe arrayOf(CustomType.Phone.ASSISTANT)
    }

    @Test
    fun `handle() with TYPE_CALLBACK sets CALLBACK type`() {
        val contact = Contact()
        PhoneHandler.handle(ContentValues().apply {
            put(Phone.NUMBER, "+1 555 12345")
            put(Phone.TYPE, Phone.TYPE_CALLBACK)
        }, contact)
        contact.phoneNumbers[0].property.types.toTypedArray() shouldBe arrayOf(CustomType.Phone.CALLBACK)
    }

    @Test
    fun `handle() with TYPE_CAR sets CAR type`() {
        val contact = Contact()
        PhoneHandler.handle(ContentValues().apply {
            put(Phone.NUMBER, "+1 555 12345")
            put(Phone.TYPE, Phone.TYPE_CAR)
        }, contact)
        contact.phoneNumbers[0].property.types.toTypedArray() shouldBe arrayOf(TelephoneType.CAR)
    }

    @Test
    fun `handle() with TYPE_COMPANY_MAIN sets COMPANY_MAIN type`() {
        val contact = Contact()
        PhoneHandler.handle(ContentValues().apply {
            put(Phone.NUMBER, "+1 555 12345")
            put(Phone.TYPE, Phone.TYPE_COMPANY_MAIN)
        }, contact)
        contact.phoneNumbers[0].property.types.toTypedArray() shouldBe arrayOf(CustomType.Phone.COMPANY_MAIN)
    }

    @Test
    fun `handle() with TYPE_FAX_HOME sets FAX and HOME types`() {
        val contact = Contact()
        PhoneHandler.handle(ContentValues().apply {
            put(Phone.NUMBER, "+1 555 12345")
            put(Phone.TYPE, Phone.TYPE_FAX_HOME)
        }, contact)
        contact.phoneNumbers[0].property.types.toTypedArray() shouldBe arrayOf(TelephoneType.FAX, TelephoneType.HOME)
    }

    @Test
    fun `handle() with TYPE_OTHER_FAX sets FAX type`() {
        val contact = Contact()
        PhoneHandler.handle(ContentValues().apply {
            put(Phone.NUMBER, "+1 555 12345")
            put(Phone.TYPE, Phone.TYPE_OTHER_FAX)
        }, contact)
        contact.phoneNumbers[0].property.types.toTypedArray() shouldBe arrayOf(TelephoneType.FAX)
    }

    @Test
    fun `handle() with TYPE_FAX_WORK sets FAX and WORK types`() {
        val contact = Contact()
        PhoneHandler.handle(ContentValues().apply {
            put(Phone.NUMBER, "+1 555 12345")
            put(Phone.TYPE, Phone.TYPE_FAX_WORK)
        }, contact)
        contact.phoneNumbers[0].property.types.toTypedArray() shouldBe arrayOf(TelephoneType.FAX, TelephoneType.WORK)
    }

    @Test
    fun `handle() with TYPE_HOME sets HOME type`() {
        val contact = Contact()
        PhoneHandler.handle(ContentValues().apply {
            put(Phone.NUMBER, "+1 555 12345")
            put(Phone.TYPE, Phone.TYPE_HOME)
        }, contact)
        contact.phoneNumbers[0].property.types.toTypedArray() shouldBe arrayOf(TelephoneType.HOME)
    }

    @Test
    fun `handle() with TYPE_ISDN sets ISDN type`() {
        val contact = Contact()
        PhoneHandler.handle(ContentValues().apply {
            put(Phone.NUMBER, "+1 555 12345")
            put(Phone.TYPE, Phone.TYPE_ISDN)
        }, contact)
        contact.phoneNumbers[0].property.types.toTypedArray() shouldBe arrayOf(TelephoneType.ISDN)
    }

    @Test
    fun `handle() with TYPE_MMS sets MMS type`() {
        val contact = Contact()
        PhoneHandler.handle(ContentValues().apply {
            put(Phone.NUMBER, "+1 555 12345")
            put(Phone.TYPE, Phone.TYPE_MMS)
        }, contact)
        contact.phoneNumbers[0].property.types.toTypedArray() shouldBe arrayOf(CustomType.Phone.MMS)
    }

    @Test
    fun `handle() with TYPE_PAGER sets PAGER type`() {
        val contact = Contact()
        PhoneHandler.handle(ContentValues().apply {
            put(Phone.NUMBER, "+1 555 12345")
            put(Phone.TYPE, Phone.TYPE_PAGER)
        }, contact)
        contact.phoneNumbers[0].property.types.toTypedArray() shouldBe arrayOf(TelephoneType.PAGER)
    }

    @Test
    fun `handle() with TYPE_WORK_PAGER sets PAGER and WORK types`() {
        val contact = Contact()
        PhoneHandler.handle(ContentValues().apply {
            put(Phone.NUMBER, "+1 555 12345")
            put(Phone.TYPE, Phone.TYPE_WORK_PAGER)
        }, contact)
        contact.phoneNumbers[0].property.types.toTypedArray() shouldBe arrayOf(TelephoneType.PAGER, TelephoneType.WORK)
    }

    @Test
    fun `handle() with TYPE_RADIO sets RADIO type`() {
        val contact = Contact()
        PhoneHandler.handle(ContentValues().apply {
            put(Phone.NUMBER, "+1 555 12345")
            put(Phone.TYPE, Phone.TYPE_RADIO)
        }, contact)
        contact.phoneNumbers[0].property.types.toTypedArray() shouldBe arrayOf(CustomType.Phone.RADIO)
    }

    @Test
    fun `handle() with TYPE_WORK sets WORK type`() {
        val contact = Contact()
        PhoneHandler.handle(ContentValues().apply {
            put(Phone.NUMBER, "+1 555 12345")
            put(Phone.TYPE, Phone.TYPE_WORK)
        }, contact)
        contact.phoneNumbers[0].property.types.toTypedArray() shouldBe arrayOf(TelephoneType.WORK)
    }

    @Test
    fun `handle() with TYPE_WORK_MOBILE sets CELL and WORK types`() {
        val contact = Contact()
        PhoneHandler.handle(ContentValues().apply {
            put(Phone.NUMBER, "+1 555 12345")
            put(Phone.TYPE, Phone.TYPE_WORK_MOBILE)
        }, contact)
        contact.phoneNumbers[0].property.types.toTypedArray() shouldBe arrayOf(TelephoneType.CELL, TelephoneType.WORK)
    }

}