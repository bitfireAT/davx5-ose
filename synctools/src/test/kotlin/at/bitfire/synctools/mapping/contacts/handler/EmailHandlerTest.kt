/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.mapping.contacts.handler

import android.content.ContentValues
import android.provider.ContactsContract.CommonDataKinds.Email
import at.bitfire.synctools.mapping.contacts.Contact
import at.bitfire.synctools.vcard.property.CustomType
import ezvcard.parameter.EmailType
import io.kotest.assertions.assertSoftly
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class EmailHandlerTest {

    @Test
    fun `handle() with empty address adds no email`() {
        val contact = Contact()
        EmailHandler.handle(ContentValues().apply {
            putNull(Email.ADDRESS)
        }, contact)
        contact.emails.shouldBeEmpty()
    }

    @Test
    fun `handle() with address adds email`() {
        val contact = Contact()
        EmailHandler.handle(ContentValues().apply {
            put(Email.ADDRESS, "test@example.com")
        }, contact)
        contact.emails[0].property.value shouldBe "test@example.com"
    }


    @Test
    fun `handle() with IS_PRIMARY=0 sets no pref`() {
        val contact = Contact()
        EmailHandler.handle(ContentValues().apply {
            put(Email.ADDRESS, "test@example.com")
            put(Email.IS_PRIMARY, 0)
        }, contact)
        contact.emails[0].property.pref.shouldBeNull()
    }

    @Test
    fun `handle() with IS_PRIMARY=1 sets pref`() {
        val contact = Contact()
        EmailHandler.handle(ContentValues().apply {
            put(Email.ADDRESS, "test@example.com")
            put(Email.IS_PRIMARY, 1)
        }, contact)
        contact.emails[0].property.pref shouldBe 1
    }


    @Test
    fun `handle() with TYPE_CUSTOM without label sets no type and no label`() {
        val contact = Contact()
        EmailHandler.handle(ContentValues().apply {
            put(Email.ADDRESS, "test@example.com")
            put(Email.TYPE, Email.TYPE_CUSTOM)
        }, contact)
        assertSoftly(contact.emails[0]) {
            property.types.shouldBeEmpty()
            label.shouldBeNull()
        }
    }

    @Test
    fun `handle() with TYPE_CUSTOM with label sets label`() {
        val contact = Contact()
        EmailHandler.handle(ContentValues().apply {
            put(Email.ADDRESS, "test@example.com")
            put(Email.TYPE, Email.TYPE_CUSTOM)
            put(Email.LABEL, "My Email")
        }, contact)
        assertSoftly(contact.emails[0]) {
            property.types.shouldBeEmpty()
            label shouldBe "My Email"
        }
    }

    @Test
    fun `handle() with TYPE_HOME sets HOME type`() {
        val contact = Contact()
        EmailHandler.handle(ContentValues().apply {
            put(Email.ADDRESS, "test@example.com")
            put(Email.TYPE, Email.TYPE_HOME)
        }, contact)
        assertSoftly(contact.emails[0]) {
            property.types.toTypedArray() shouldBe arrayOf(EmailType.HOME)
            label.shouldBeNull()
        }
    }

    @Test
    fun `handle() with TYPE_OTHER sets no type`() {
        val contact = Contact()
        EmailHandler.handle(ContentValues().apply {
            put(Email.ADDRESS, "test@example.com")
            put(Email.TYPE, Email.TYPE_OTHER)
        }, contact)
        assertSoftly(contact.emails[0]) {
            property.types.shouldBeEmpty()
            label.shouldBeNull()
        }
    }

    @Test
    fun `handle() with TYPE_WORK sets WORK type`() {
        val contact = Contact()
        EmailHandler.handle(ContentValues().apply {
            put(Email.ADDRESS, "test@example.com")
            put(Email.TYPE, Email.TYPE_WORK)
        }, contact)
        assertSoftly(contact.emails[0]) {
            property.types.toTypedArray() shouldBe arrayOf(EmailType.WORK)
            label.shouldBeNull()
        }
    }

    @Test
    fun `handle() with TYPE_MOBILE sets MOBILE type`() {
        val contact = Contact()
        EmailHandler.handle(ContentValues().apply {
            put(Email.ADDRESS, "test@example.com")
            put(Email.TYPE, Email.TYPE_MOBILE)
        }, contact)
        assertSoftly(contact.emails[0]) {
            property.types.toTypedArray() shouldBe arrayOf(CustomType.Email.MOBILE)
            label.shouldBeNull()
        }
    }

}