/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.mapping.contacts.builder

import android.net.Uri
import android.provider.ContactsContract.CommonDataKinds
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
class ImBuilderTest {

    @Test
    fun `build() without IMPPs returns no rows`() {
        ImBuilder(Uri.EMPTY, null, Contact(), false).build().also { result ->
            result.shouldBeEmpty()
        }
    }


    @Test
    fun `build() with empty handle returns no rows`() {
        ImBuilder(Uri.EMPTY, null, Contact().apply {
            impps += LabeledProperty(Impp(""))
        }, false).build().also { result ->
            result.shouldBeEmpty()
        }
    }

    @Test
    fun `build() with handle without protocol returns no rows`() {
        ImBuilder(Uri.EMPTY, null, Contact().apply {
            impps += LabeledProperty(Impp("test@example.com"))
        }, false).build().also { result ->
            result.shouldBeEmpty()
        }
    }

    @Test
    fun `build() with handle with protocol sets PROTOCOL and DATA`() {
        ImBuilder(Uri.EMPTY, null, Contact().apply {
            impps += LabeledProperty(Impp.xmpp("jabber@example.com"))
        }, false).build().also { result ->
            assertSoftly(result.shouldBeSingle().values) {
                get(CommonDataKinds.Im.PROTOCOL) shouldBe CommonDataKinds.Im.PROTOCOL_CUSTOM
                get(CommonDataKinds.Im.CUSTOM_PROTOCOL) shouldBe "xmpp"
                get(CommonDataKinds.Im.DATA) shouldBe "jabber@example.com"
            }
        }
    }


    @Test
    fun `build() with sip URI returns no rows`() {
        ImBuilder(Uri.EMPTY, null, Contact().apply {
            impps += LabeledProperty(Impp("sip:voip@example.com"))
        }, false).build().also { result ->
            result.shouldBeEmpty()
        }
    }


    @Test
    fun `build() with label sets TYPE_CUSTOM and LABEL`() {
        ImBuilder(Uri.EMPTY, null, Contact().apply {
            impps += LabeledProperty(Impp.xmpp("jabber@example.com"), "Label")
        }, false).build().also { result ->
            assertSoftly(result[0].values) {
                get(CommonDataKinds.Im.TYPE) shouldBe CommonDataKinds.Im.TYPE_CUSTOM
                get(CommonDataKinds.Im.LABEL) shouldBe "Label"
            }
        }
    }


    @Test
    fun `build() sets MIMETYPE`() {
        ImBuilder(Uri.EMPTY, null, Contact().apply {
            impps += LabeledProperty(Impp.xmpp("jabber@example.com"))
        }, false).build().also { result ->
            result[0].values[CommonDataKinds.Im.MIMETYPE] shouldBe CommonDataKinds.Im.CONTENT_ITEM_TYPE
        }
    }


    @Test
    fun `build() with sip protocol returns no rows`() {
        ImBuilder(Uri.EMPTY, null, Contact().apply {
            impps += LabeledProperty(Impp.sip("voip@example.com"))
        }, false).build().also { result ->
            // handled by SipAddressHandler
            result.shouldBeEmpty()
        }
    }


    @Test
    fun `build() with HOME type sets TYPE_HOME`() {
        ImBuilder(Uri.EMPTY, null, Contact().apply {
            impps += LabeledProperty(Impp.xmpp("jabber@example.com").apply {
                types.add(ImppType.HOME)
            })
        }, false).build().also { result ->
            result[0].values[CommonDataKinds.Im.TYPE] shouldBe CommonDataKinds.Im.TYPE_HOME
        }
    }

    @Test
    fun `build() with type not in Android sets TYPE_OTHER`() {
        // some vCard type that is not supported by Android
        ImBuilder(Uri.EMPTY, null, Contact().apply {
            impps += LabeledProperty(Impp.xmpp("jabber@example.com").apply {
                types.add(ImppType.MOBILE)
            })
        }, false).build().also { result ->
            result[0].values[CommonDataKinds.Im.TYPE] shouldBe CommonDataKinds.Im.TYPE_OTHER
        }
    }

    @Test
    fun `build() with WORK type sets TYPE_WORK`() {
        ImBuilder(Uri.EMPTY, null, Contact().apply {
            impps += LabeledProperty(Impp.xmpp("jabber@example.com").apply {
                types.add(ImppType.WORK)
            })
        }, false).build().also { result ->
            result[0].values[CommonDataKinds.Im.TYPE] shouldBe CommonDataKinds.Im.TYPE_WORK
        }
    }

}