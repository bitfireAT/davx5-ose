/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.mapping.contacts.handler

import android.content.ContentValues
import android.provider.ContactsContract.CommonDataKinds.SipAddress
import at.bitfire.synctools.mapping.contacts.Contact
import ezvcard.parameter.ImppType
import io.kotest.assertions.assertSoftly
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SipAddressHandlerTest {

    @Test
    fun `handle() with empty SIP_ADDRESS adds no IMPP`() {
        val contact = Contact()
        SipAddressHandler.handle(ContentValues().apply {
            putNull(SipAddress.SIP_ADDRESS)
        }, contact)
        contact.impps.shouldBeEmpty()
    }

    @Test
    fun `handle() with SIP_ADDRESS sets handle`() {
        val contact = Contact()
        SipAddressHandler.handle(ContentValues().apply {
            put(SipAddress.SIP_ADDRESS, "voip@example.com")
        }, contact)
        contact.impps[0].property.handle shouldBe "voip@example.com"
    }


    @Test
    fun `handle() with TYPE_CUSTOM without label sets no type and no label`() {
        val contact = Contact()
        SipAddressHandler.handle(ContentValues().apply {
            put(SipAddress.SIP_ADDRESS, "voip@example.com")
            put(SipAddress.TYPE, SipAddress.TYPE_CUSTOM)
        }, contact)
        assertSoftly(contact.impps[0]) {
            property.types.shouldBeEmpty()
            label.shouldBeNull()
        }
    }

    @Test
    fun `handle() with TYPE_CUSTOM with label sets label`() {
        val contact = Contact()
        SipAddressHandler.handle(ContentValues().apply {
            put(SipAddress.SIP_ADDRESS, "voip@example.com")
            put(SipAddress.TYPE, SipAddress.TYPE_CUSTOM)
            put(SipAddress.LABEL, "New SIP Type")
        }, contact)
        assertSoftly(contact.impps[0]) {
            property.types.shouldBeEmpty()
            label shouldBe "New SIP Type"
        }
    }

    @Test
    fun `handle() with TYPE_HOME sets HOME type`() {
        val contact = Contact()
        SipAddressHandler.handle(ContentValues().apply {
            put(SipAddress.SIP_ADDRESS, "voip@example.com")
            put(SipAddress.TYPE, SipAddress.TYPE_HOME)
        }, contact)
        contact.impps[0].property.types[0] shouldBe ImppType.HOME
    }

    @Test
    fun `handle() with TYPE_OTHER sets no type`() {
        val contact = Contact()
        SipAddressHandler.handle(ContentValues().apply {
            put(SipAddress.SIP_ADDRESS, "voip@example.com")
            put(SipAddress.TYPE, SipAddress.TYPE_OTHER)
        }, contact)
        contact.impps[0].property.types.shouldBeEmpty()
    }

    @Test
    fun `handle() with TYPE_WORK sets WORK type`() {
        val contact = Contact()
        SipAddressHandler.handle(ContentValues().apply {
            put(SipAddress.SIP_ADDRESS, "voip@example.com")
            put(SipAddress.TYPE, SipAddress.TYPE_WORK)
        }, contact)
        contact.impps[0].property.types[0] shouldBe ImppType.WORK
    }

}