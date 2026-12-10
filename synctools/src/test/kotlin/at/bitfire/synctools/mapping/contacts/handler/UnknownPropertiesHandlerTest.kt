/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.mapping.contacts.handler

import android.content.ContentValues
import at.bitfire.synctools.mapping.contacts.Contact
import at.bitfire.synctools.storage.contacts.AddressContract
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class UnknownPropertiesHandlerTest {

    @Test
    fun `handle() with empty UNKNOWN_PROPERTIES sets no unknown properties`() {
        val contact = Contact()
        UnknownPropertiesHandler.handle(ContentValues().apply {
            putNull(AddressContract.UnknownProperty.UNKNOWN_PROPERTIES)
        }, contact)
        contact.unknownProperties.shouldBeNull()
    }

    @Test
    fun `handle() with UNKNOWN_PROPERTIES sets unknown properties`() {
        val contact = Contact()
        UnknownPropertiesHandler.handle(ContentValues().apply {
            put(AddressContract.UnknownProperty.UNKNOWN_PROPERTIES, "X-TEST:12345")
        }, contact)
        contact.unknownProperties shouldBe "X-TEST:12345"
    }

}
