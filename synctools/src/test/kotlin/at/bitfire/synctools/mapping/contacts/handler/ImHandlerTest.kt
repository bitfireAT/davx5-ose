/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.mapping.contacts.handler

import android.content.ContentValues
import android.provider.ContactsContract.CommonDataKinds.Im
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
class ImHandlerTest {

    @Test
    fun `handle() without DATA adds no IMPP`() {
        val contact = Contact()
        ImHandler.handle(ContentValues().apply {
            put(Im.PROTOCOL, Im.PROTOCOL_CUSTOM)
            put(Im.CUSTOM_PROTOCOL, "new-messenger")
        }, contact)
        contact.impps.shouldBeEmpty()
    }

    @Test
    fun `handle() with DATA sets handle`() {
        val contact = Contact()
        ImHandler.handle(ContentValues().apply {
            put(Im.PROTOCOL, Im.PROTOCOL_CUSTOM)
            put(Im.CUSTOM_PROTOCOL, "new-messenger")
            put(Im.DATA, "messenger-id")
        }, contact)
        contact.impps[0].property.handle shouldBe "messenger-id"
    }


    @Test
    fun `handle() with PROTOCOL_CUSTOM sets custom protocol`() {
        val contact = Contact()
        ImHandler.handle(ContentValues().apply {
            put(Im.PROTOCOL, Im.PROTOCOL_CUSTOM)
            put(Im.CUSTOM_PROTOCOL, "new-messenger")
            put(Im.DATA, "id")
        }, contact)
        contact.impps[0].property.protocol shouldBe "new-messenger"
    }

    @Test
    fun `handle() with empty PROTOCOL adds no IMPP`() {
        val contact = Contact()
        ImHandler.handle(ContentValues().apply {
            putNull(Im.PROTOCOL)
        }, contact)
        contact.impps.shouldBeEmpty()
    }

    @Test
    fun `handle() with legacy PROTOCOL_AIM sets aim protocol`() {
        val contact = Contact()
        ImHandler.handle(ContentValues().apply {
            put(Im.PROTOCOL, Im.PROTOCOL_AIM)
            put(Im.DATA, "aim-id")
        }, contact)
        contact.impps[0].property.protocol shouldBe "aim"
    }


    @Test
    fun `handle() with TYPE_CUSTOM without label sets no type and no label`() {
        val contact = Contact()
        ImHandler.handle(ContentValues().apply {
            put(Im.PROTOCOL, Im.PROTOCOL_CUSTOM)
            put(Im.CUSTOM_PROTOCOL, "new-messenger")
            put(Im.DATA, "messenger-id")
            put(Im.TYPE, Im.TYPE_CUSTOM)
        }, contact)
        assertSoftly(contact.impps[0]) {
            property.types.shouldBeEmpty()
            label.shouldBeNull()
        }
    }

    @Test
    fun `handle() with TYPE_CUSTOM with label sets label`() {
        val contact = Contact()
        ImHandler.handle(ContentValues().apply {
            put(Im.PROTOCOL, Im.PROTOCOL_CUSTOM)
            put(Im.CUSTOM_PROTOCOL, "new-messenger")
            put(Im.DATA, "messenger-id")
            put(Im.TYPE, Im.TYPE_CUSTOM)
            put(Im.LABEL, "New Messenger")
        }, contact)
        assertSoftly(contact.impps[0]) {
            property.types.shouldBeEmpty()
            label shouldBe "New Messenger"
        }
    }

    @Test
    fun `handle() with TYPE_HOME sets HOME type`() {
        val contact = Contact()
        ImHandler.handle(ContentValues().apply {
            put(Im.PROTOCOL, Im.PROTOCOL_CUSTOM)
            put(Im.CUSTOM_PROTOCOL, "new-messenger")
            put(Im.DATA, "messenger-id")
            put(Im.TYPE, Im.TYPE_HOME)
        }, contact)
        contact.impps[0].property.types[0] shouldBe ImppType.HOME
    }

    @Test
    fun `handle() with TYPE_OTHER sets no type`() {
        val contact = Contact()
        ImHandler.handle(ContentValues().apply {
            put(Im.PROTOCOL, Im.PROTOCOL_CUSTOM)
            put(Im.CUSTOM_PROTOCOL, "new-messenger")
            put(Im.DATA, "messenger-id")
            put(Im.TYPE, Im.TYPE_OTHER)
        }, contact)
        contact.impps[0].property.types.shouldBeEmpty()
    }

    @Test
    fun `handle() with TYPE_WORK sets WORK type`() {
        val contact = Contact()
        ImHandler.handle(ContentValues().apply {
            put(Im.PROTOCOL, Im.PROTOCOL_CUSTOM)
            put(Im.CUSTOM_PROTOCOL, "new-messenger")
            put(Im.DATA, "messenger-id")
            put(Im.TYPE, Im.TYPE_WORK)
        }, contact)
        contact.impps[0].property.types[0] shouldBe ImppType.WORK
    }


    // tests for helpers

    @Test
    fun `protocolToUriScheme() lowercases and strips invalid characters`() {
        ImHandler.protocolToUriScheme(null).shouldBeNull()
        ImHandler.protocolToUriScheme("") shouldBe ""
        ImHandler.protocolToUriScheme("PrO/ätO\\cOl") shouldBe "protocol"
    }

}