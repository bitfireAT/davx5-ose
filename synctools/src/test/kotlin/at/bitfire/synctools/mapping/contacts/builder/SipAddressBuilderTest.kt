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
import io.kotest.assertions.assertSoftly
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldBeSingle
import io.kotest.matchers.shouldBe
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SipAddressBuilderTest {

    @Test
    fun `build() without IMPPs returns no rows`() {
        SipAddressBuilder(Uri.EMPTY, null, Contact(), false).build().also { result ->
            result.shouldBeEmpty()
        }
    }


    @Test
    fun `build() with empty handle returns no rows`() {
        SipAddressBuilder(Uri.EMPTY, null, Contact().apply {
            impps += LabeledProperty(Impp(""))
        }, false).build().also { result ->
            result.shouldBeEmpty()
        }
    }

    @Test
    fun `build() with non-sip IMPP returns no rows`() {
        SipAddressBuilder(Uri.EMPTY, null, Contact().apply {
            impps += LabeledProperty(Impp.xmpp("test@example.com"))
        }, false).build().also { result ->
            result.shouldBeEmpty()
        }
    }

    @Test
    fun `build() with sip IMPP sets SIP_ADDRESS`() {
        SipAddressBuilder(Uri.EMPTY, null, Contact().apply {
            impps += LabeledProperty(Impp.sip("voip@example.com"))
        }, false).build().also { result ->
            result.shouldBeSingle().values[SipAddress.SIP_ADDRESS] shouldBe "voip@example.com"
        }
    }


    @Test
    fun `build() with label sets TYPE_CUSTOM and LABEL`() {
        SipAddressBuilder(Uri.EMPTY, null, Contact().apply {
            impps += LabeledProperty(Impp.sip("voip@example.com"), "Label")
        }, false).build().also { result ->
            assertSoftly(result[0].values) {
                get(SipAddress.TYPE) shouldBe SipAddress.TYPE_CUSTOM
                get(SipAddress.LABEL) shouldBe "Label"
            }
        }
    }


    @Test
    fun `build() sets MIMETYPE`() {
        SipAddressBuilder(Uri.EMPTY, null, Contact().apply {
            impps += LabeledProperty(Impp.sip("voip@example.com"))
        }, false).build().also { result ->
            result[0].values[SipAddress.MIMETYPE] shouldBe SipAddress.CONTENT_ITEM_TYPE
        }
    }


    @Test
    fun `build() with HOME type sets TYPE_HOME`() {
        SipAddressBuilder(Uri.EMPTY, null, Contact().apply {
            impps += LabeledProperty(Impp.sip("voip@example.com").apply {
                types.add(ImppType.HOME)
            })
        }, false).build().also { result ->
            result[0].values[SipAddress.TYPE] shouldBe SipAddress.TYPE_HOME
        }
    }

    @Test
    fun `build() with type not in Android sets TYPE_OTHER`() {
        // some vCard type that is not supported by Android
        SipAddressBuilder(Uri.EMPTY, null, Contact().apply {
            impps += LabeledProperty(Impp.sip("voip@example.com").apply {
                types.add(ImppType.MOBILE)
            })
        }, false).build().also { result ->
            result[0].values[SipAddress.TYPE] shouldBe SipAddress.TYPE_OTHER
        }
    }

    @Test
    fun `build() with WORK type sets TYPE_WORK`() {
        SipAddressBuilder(Uri.EMPTY, null, Contact().apply {
            impps += LabeledProperty(Impp.sip("voip@example.com").apply {
                types.add(ImppType.WORK)
            })
        }, false).build().also { result ->
            result[0].values[SipAddress.TYPE] shouldBe SipAddress.TYPE_WORK
        }
    }

}