/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.mapping.contacts.handler

import android.content.ContentValues
import android.provider.ContactsContract.CommonDataKinds.StructuredName
import at.bitfire.synctools.mapping.contacts.Contact
import io.kotest.assertions.assertSoftly
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class StructuredNameHandlerTest {

    @Test
    fun `handle() with empty values sets no name parts`() {
        val contact = Contact()
        StructuredNameHandler.handle(ContentValues().apply {
            putNull(StructuredName.FAMILY_NAME)
        }, contact)
        assertSoftly(contact) {
            prefix.shouldBeNull()
            givenName.shouldBeNull()
            middleName.shouldBeNull()
            familyName.shouldBeNull()
            suffix.shouldBeNull()
            phoneticGivenName.shouldBeNull()
            phoneticMiddleName.shouldBeNull()
            phoneticFamilyName.shouldBeNull()
        }
    }

    @Test
    fun `handle() with values sets all name parts`() {
        val contact = Contact()
        StructuredNameHandler.handle(ContentValues().apply {
            put(StructuredName.PREFIX, "P.")
            put(StructuredName.GIVEN_NAME, "Given")
            put(StructuredName.MIDDLE_NAME, "Middle")
            put(StructuredName.FAMILY_NAME, "Family")
            put(StructuredName.SUFFIX, "S")
            put(StructuredName.PHONETIC_GIVEN_NAME, "PhoneticGiven")
            put(StructuredName.PHONETIC_MIDDLE_NAME, "PhoneticMiddle")
            put(StructuredName.PHONETIC_FAMILY_NAME, "PhoneticFamily")
        }, contact)
        assertSoftly(contact) {
            prefix shouldBe "P."
            givenName shouldBe "Given"
            middleName shouldBe "Middle"
            familyName shouldBe "Family"
            suffix shouldBe "S"
            phoneticGivenName shouldBe "PhoneticGiven"
            phoneticMiddleName shouldBe "PhoneticMiddle"
            phoneticFamilyName shouldBe "PhoneticFamily"
        }
    }

}