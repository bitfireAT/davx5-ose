/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.mapping.contacts.builder

import android.net.Uri
import android.provider.ContactsContract.CommonDataKinds.StructuredName
import at.bitfire.synctools.mapping.contacts.Contact
import at.bitfire.synctools.mapping.contacts.LabeledProperty
import ezvcard.property.Email
import ezvcard.property.Nickname
import ezvcard.property.Organization
import ezvcard.property.Telephone
import io.kotest.assertions.assertSoftly
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldBeSingle
import io.kotest.matchers.shouldBe
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class StructuredNameBuilderTest {

    @Test
    fun `build() without name returns no rows`() {
        StructuredNameBuilder(Uri.EMPTY, null, Contact(), false).build().also { result ->
            result.shouldBeEmpty()
        }
    }

    @Test
    fun `build() with display name from email only returns no rows`() {
        StructuredNameBuilder(Uri.EMPTY, null, Contact().apply {
            displayName = "test@example.com"
            emails.add(LabeledProperty(Email("test@example.com")))
        }, false).build().also { result ->
            result.shouldBeEmpty()
        }
    }

    @Test
    fun `build() with display name from nickname only returns no rows`() {
        StructuredNameBuilder(Uri.EMPTY, null, Contact().apply {
            displayName = "Foo"
            nickName = LabeledProperty(Nickname().apply {
                values.add("Foo")
            })
        }, false).build().also { result ->
            result.shouldBeEmpty()
        }
    }

    @Test
    fun `build() with display name from organization only returns no rows`() {
        StructuredNameBuilder(Uri.EMPTY, null, Contact().apply {
            displayName = "Only A Company"
            organization = Organization().apply {
                values.add("Only A Company")
            }
        }, false).build().also { result ->
            result.shouldBeEmpty()
        }
    }

    @Test
    fun `build() with display name from joined organization only returns no rows`() {
        StructuredNameBuilder(Uri.EMPTY, null, Contact().apply {
            displayName = "Only / A / Company"
            organization = Organization().apply {
                values.addAll(arrayOf("Only", "A", "Company"))
            }
        }, false).build().also { result ->
            result.shouldBeEmpty()
        }
    }

    @Test
    fun `build() with display name from phone number only returns no rows`() {
        StructuredNameBuilder(Uri.EMPTY, null, Contact().apply {
            displayName = "+12345"
            phoneNumbers.add(LabeledProperty(Telephone("+12345")))
        }, false).build().also { result ->
            result.shouldBeEmpty()
        }
    }

    @Test
    fun `build() with display name from UID only returns no rows`() {
        StructuredNameBuilder(Uri.EMPTY, null, Contact().apply {
            displayName = "e6d19ebc-992a-4fef-9a56-84eab8b3bd9c"
            uid = "e6d19ebc-992a-4fef-9a56-84eab8b3bd9c"
        }, false).build().also { result ->
            result.shouldBeEmpty()
        }
    }

    @Test
    fun `build() with name parts sets all values`() {
        StructuredNameBuilder(Uri.EMPTY, null, Contact().apply {
            prefix = "P."
            givenName = "Given"
            middleName = "Middle"
            familyName = "Family"
            suffix = "S"

            phoneticGivenName = "Phonetic Given"
            phoneticMiddleName = "Phonetic Middle"
            phoneticFamilyName = "Phonetic Family"
        }, false).build().also { result ->
            assertSoftly(result.shouldBeSingle().values) {
                get(StructuredName.MIMETYPE) shouldBe StructuredName.CONTENT_ITEM_TYPE

                get(StructuredName.PREFIX) shouldBe "P."
                get(StructuredName.GIVEN_NAME) shouldBe "Given"
                get(StructuredName.MIDDLE_NAME) shouldBe "Middle"
                get(StructuredName.FAMILY_NAME) shouldBe "Family"
                get(StructuredName.SUFFIX) shouldBe "S"

                get(StructuredName.PHONETIC_GIVEN_NAME) shouldBe "Phonetic Given"

                get(StructuredName.PHONETIC_MIDDLE_NAME) shouldBe "Phonetic Middle"
                get(StructuredName.PHONETIC_FAMILY_NAME) shouldBe "Phonetic Family"
            }
        }
    }

}