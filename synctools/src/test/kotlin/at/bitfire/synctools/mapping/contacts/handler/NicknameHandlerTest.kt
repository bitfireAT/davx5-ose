/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.mapping.contacts.handler

import android.content.ContentValues
import android.provider.ContactsContract.CommonDataKinds.Nickname
import at.bitfire.synctools.mapping.contacts.Contact
import at.bitfire.synctools.vcard.property.CustomType
import io.kotest.assertions.assertSoftly
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class NicknameHandlerTest {

    @Test
    fun `handle() with empty NAME sets no nickname`() {
        val contact = Contact()
        NicknameHandler.handle(ContentValues().apply {
            putNull(Nickname.NAME)
        }, contact)
        contact.nickName.shouldBeNull()
    }


    @Test
    fun `handle() with TYPE_CUSTOM without label sets no label`() {
        val contact = Contact()
        NicknameHandler.handle(ContentValues().apply {
            put(Nickname.NAME, "Nick")
            put(Nickname.TYPE, Nickname.TYPE_CUSTOM)
        }, contact)
        assertSoftly(contact.nickName.shouldNotBeNull()) {
            property.values[0] shouldBe "Nick"
            label.shouldBeNull()
        }
    }

    @Test
    fun `handle() with TYPE_CUSTOM with label sets label`() {
        val contact = Contact()
        NicknameHandler.handle(ContentValues().apply {
            put(Nickname.NAME, "Nick")
            put(Nickname.TYPE, Nickname.TYPE_CUSTOM)
            put(Nickname.LABEL, "Label")
        }, contact)
        assertSoftly(contact.nickName.shouldNotBeNull()) {
            property.values[0] shouldBe "Nick"
            label shouldBe "Label"
        }
    }

    @Test
    fun `handle() with TYPE_INITIALS sets INITIALS type`() {
        val contact = Contact()
        NicknameHandler.handle(ContentValues().apply {
            put(Nickname.NAME, "I1")
            put(Nickname.TYPE, Nickname.TYPE_INITIALS)
        }, contact)
        assertSoftly(contact.nickName.shouldNotBeNull()) {
            property.values[0] shouldBe "I1"
            property.type shouldBe CustomType.Nickname.INITIALS
        }
    }

    @Test
    fun `handle() with TYPE_MAIDEN_NAME sets MAIDEN_NAME type`() {
        val contact = Contact()
        NicknameHandler.handle(ContentValues().apply {
            put(Nickname.NAME, "Mai Den")
            put(Nickname.TYPE, Nickname.TYPE_MAIDEN_NAME)
        }, contact)
        assertSoftly(contact.nickName.shouldNotBeNull()) {
            property.values[0] shouldBe "Mai Den"
            property.type shouldBe CustomType.Nickname.MAIDEN_NAME
        }
    }

    @Test
    fun `handle() with TYPE_SHORT_NAME sets SHORT_NAME type`() {
        val contact = Contact()
        NicknameHandler.handle(ContentValues().apply {
            put(Nickname.NAME, "Short Name")
            put(Nickname.TYPE, Nickname.TYPE_SHORT_NAME)
        }, contact)
        assertSoftly(contact.nickName.shouldNotBeNull()) {
            property.values[0] shouldBe "Short Name"
            property.type shouldBe CustomType.Nickname.SHORT_NAME
        }
    }

}