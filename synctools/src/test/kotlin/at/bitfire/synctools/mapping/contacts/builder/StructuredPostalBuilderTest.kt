/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.mapping.contacts.builder

import android.net.Uri
import android.provider.ContactsContract.CommonDataKinds.StructuredPostal
import at.bitfire.synctools.mapping.contacts.Contact
import at.bitfire.synctools.mapping.contacts.LabeledProperty
import ezvcard.parameter.AddressType
import ezvcard.property.Address
import io.kotest.assertions.assertSoftly
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldBeSingle
import io.kotest.matchers.maps.shouldContainAll
import io.kotest.matchers.shouldBe
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class StructuredPostalBuilderTest {

    @Test
    fun `build() without addresses returns no rows`() {
        val result = StructuredPostalBuilder(Uri.EMPTY, null, Contact(), false).build()

        result.shouldBeEmpty()
    }


    @Test
    fun `build() with label sets TYPE_CUSTOM and LABEL`() {
        val c = Contact().apply {
            addresses += LabeledProperty(Address().apply {
                streetAddress = "Street"
            }, "Label")
        }

        val result = StructuredPostalBuilder(Uri.EMPTY, null, c, false).build()

        result[0].values shouldContainAll mapOf(
            StructuredPostal.TYPE to StructuredPostal.TYPE_CUSTOM,
            StructuredPostal.LABEL to "Label"
        )
    }


    @Test
    fun `build() with address parts sets all values and formatted address`() {
        val result = StructuredPostalBuilder(Uri.EMPTY, null, Contact().apply {
            addresses += LabeledProperty(Address().apply {
                streetAddresses += "Street 1"
                streetAddresses += "(Corner Street 2)"
                extendedAddress = "Hood"
                poBox = "PO Box 123"
                locality = "City"
                region = "Region"
                postalCode = "ZIP"
                country = "Country"
            })
        }, false).build()

        assertSoftly(result.shouldBeSingle().values) {
            get(StructuredPostal.MIMETYPE) shouldBe StructuredPostal.CONTENT_ITEM_TYPE

            get(StructuredPostal.STREET) shouldBe "Street 1\n(Corner Street 2)"
            get(StructuredPostal.POBOX) shouldBe "PO Box 123"
            get(StructuredPostal.NEIGHBORHOOD) shouldBe "Hood"
            get(StructuredPostal.CITY) shouldBe "City"
            get(StructuredPostal.REGION) shouldBe "Region"
            get(StructuredPostal.POSTCODE) shouldBe "ZIP"
            get(StructuredPostal.COUNTRY) shouldBe "Country"

            get(StructuredPostal.FORMATTED_ADDRESS) shouldBe "Street 1\n" +     // European format
                    "(Corner Street 2)\n" +
                    "PO Box 123\n" +
                    "Hood\n" +
                    "ZIP City\n" +
                    "Country (Region)"
        }
    }


    @Test
    fun `build() with HOME type sets TYPE_HOME`() {
        val c = Contact().apply {
            addresses += LabeledProperty(Address().apply {
                streetAddress = "Street"
                types += AddressType.HOME
            })
        }

        val result = StructuredPostalBuilder(Uri.EMPTY, null, c, false).build()

        result[0].values[StructuredPostal.TYPE] shouldBe StructuredPostal.TYPE_HOME
    }

    @Test
    fun `build() without type sets TYPE_OTHER`() {
        val c = Contact().apply {
            addresses += LabeledProperty(Address().apply {
                streetAddress = "Street"
            })
        }

        val result = StructuredPostalBuilder(Uri.EMPTY, null, c, false).build()

        result[0].values[StructuredPostal.TYPE] shouldBe StructuredPostal.TYPE_OTHER
    }

    @Test
    fun `build() with WORK type sets TYPE_WORK`() {
        val c = Contact().apply {
            addresses += LabeledProperty(Address().apply {
                streetAddress = "Street"
                types += AddressType.WORK
            })
        }

        val result = StructuredPostalBuilder(Uri.EMPTY, null, c, false).build()

        result[0].values[StructuredPostal.TYPE] shouldBe StructuredPostal.TYPE_WORK
    }

}