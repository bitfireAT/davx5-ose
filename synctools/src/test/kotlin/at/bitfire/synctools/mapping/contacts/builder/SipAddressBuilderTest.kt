/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.mapping.contacts.builder

import android.net.Uri
import android.provider.ContactsContract.CommonDataKinds.SipAddress
import at.bitfire.synctools.mapping.contacts.Contact
import at.bitfire.synctools.mapping.contacts.LabeledProperty
import ezvcard.parameter.ImppType
import ezvcard.property.Impp
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldBeSingle
import io.kotest.matchers.maps.shouldContainAll
import io.kotest.matchers.shouldBe
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SipAddressBuilderTest {

    @Test
    fun `build() without IMPPs returns no rows`() {
        val result = SipAddressBuilder(Uri.EMPTY, null, Contact(), false).build()

        result.shouldBeEmpty()
    }


    @Test
    fun `build() with empty handle returns no rows`() {
        val result = SipAddressBuilder(Uri.EMPTY, null, Contact().apply {
            impps += LabeledProperty(Impp(""))
        }, false).build()

        result.shouldBeEmpty()
    }

    @Test
    fun `build() with non-sip IMPP returns no rows`() {
        val result = SipAddressBuilder(Uri.EMPTY, null, Contact().apply {
            impps += LabeledProperty(Impp.xmpp("test@example.com"))
        }, false).build()

        result.shouldBeEmpty()
    }

    @Test
    fun `build() with sip IMPP sets SIP_ADDRESS`() {
        val result = SipAddressBuilder(Uri.EMPTY, null, Contact().apply {
            impps += LabeledProperty(Impp.sip("voip@example.com"))
        }, false).build()

        result.shouldBeSingle().values[SipAddress.SIP_ADDRESS] shouldBe "voip@example.com"
    }


    @Test
    fun `build() with label sets TYPE_CUSTOM and LABEL`() {
        val result = SipAddressBuilder(Uri.EMPTY, null, Contact().apply {
            impps += LabeledProperty(Impp.sip("voip@example.com"), "Label")
        }, false).build()

        result[0].values shouldContainAll mapOf(
            SipAddress.TYPE to SipAddress.TYPE_CUSTOM,
            SipAddress.LABEL to "Label"
        )
    }


    @Test
    fun `build() sets MIMETYPE`() {
        val result = SipAddressBuilder(Uri.EMPTY, null, Contact().apply {
            impps += LabeledProperty(Impp.sip("voip@example.com"))
        }, false).build()

        result[0].values[SipAddress.MIMETYPE] shouldBe SipAddress.CONTENT_ITEM_TYPE
    }


    @Test
    fun `build() with HOME type sets TYPE_HOME`() {
        val result = SipAddressBuilder(Uri.EMPTY, null, Contact().apply {
            impps += LabeledProperty(Impp.sip("voip@example.com").apply {
                types.add(ImppType.HOME)
            })
        }, false).build()

        result[0].values[SipAddress.TYPE] shouldBe SipAddress.TYPE_HOME
    }

    @Test
    fun `build() with type not in Android sets TYPE_OTHER`() {
        // some vCard type that is not supported by Android
        val result = SipAddressBuilder(Uri.EMPTY, null, Contact().apply {
            impps += LabeledProperty(Impp.sip("voip@example.com").apply {
                types.add(ImppType.MOBILE)
            })
        }, false).build()

        result[0].values[SipAddress.TYPE] shouldBe SipAddress.TYPE_OTHER
    }

    @Test
    fun `build() with WORK type sets TYPE_WORK`() {
        val result = SipAddressBuilder(Uri.EMPTY, null, Contact().apply {
            impps += LabeledProperty(Impp.sip("voip@example.com").apply {
                types.add(ImppType.WORK)
            })
        }, false).build()

        result[0].values[SipAddress.TYPE] shouldBe SipAddress.TYPE_WORK
    }

}