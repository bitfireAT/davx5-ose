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
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldBeSingle
import io.kotest.matchers.maps.shouldContainAll
import io.kotest.matchers.shouldBe
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ImBuilderTest {

    @Test
    fun `build() without IMPPs returns no rows`() {
        val result = ImBuilder(Uri.EMPTY, null, Contact(), false).build()

        result.shouldBeEmpty()
    }


    @Test
    fun `build() with empty handle returns no rows`() {
        val result = ImBuilder(Uri.EMPTY, null, Contact().apply {
            impps += LabeledProperty(Impp(""))
        }, false).build()

        result.shouldBeEmpty()
    }

    @Test
    fun `build() with handle without protocol returns no rows`() {
        val result = ImBuilder(Uri.EMPTY, null, Contact().apply {
            impps += LabeledProperty(Impp("test@example.com"))
        }, false).build()

        result.shouldBeEmpty()
    }

    @Test
    fun `build() with handle with protocol sets PROTOCOL and DATA`() {
        val result = ImBuilder(Uri.EMPTY, null, Contact().apply {
            impps += LabeledProperty(Impp.xmpp("jabber@example.com"))
        }, false).build()

        result.shouldBeSingle().values shouldContainAll mapOf(
            CommonDataKinds.Im.PROTOCOL to CommonDataKinds.Im.PROTOCOL_CUSTOM,
            CommonDataKinds.Im.CUSTOM_PROTOCOL to "xmpp",
            CommonDataKinds.Im.DATA to "jabber@example.com"
        )
    }


    @Test
    fun `build() with sip URI returns no rows`() {
        val result = ImBuilder(Uri.EMPTY, null, Contact().apply {
            impps += LabeledProperty(Impp("sip:voip@example.com"))
        }, false).build()

        result.shouldBeEmpty()
    }


    @Test
    fun `build() with label sets TYPE_CUSTOM and LABEL`() {
        val result = ImBuilder(Uri.EMPTY, null, Contact().apply {
            impps += LabeledProperty(Impp.xmpp("jabber@example.com"), "Label")
        }, false).build()

        result[0].values shouldContainAll mapOf(
            CommonDataKinds.Im.TYPE to CommonDataKinds.Im.TYPE_CUSTOM,
            CommonDataKinds.Im.LABEL to "Label"
        )
    }


    @Test
    fun `build() sets MIMETYPE`() {
        val result = ImBuilder(Uri.EMPTY, null, Contact().apply {
            impps += LabeledProperty(Impp.xmpp("jabber@example.com"))
        }, false).build()

        result[0].values[CommonDataKinds.Im.MIMETYPE] shouldBe CommonDataKinds.Im.CONTENT_ITEM_TYPE
    }


    @Test
    fun `build() with sip protocol returns no rows`() {
        val result = ImBuilder(Uri.EMPTY, null, Contact().apply {
            impps += LabeledProperty(Impp.sip("voip@example.com"))
        }, false).build()

        // handled by SipAddressHandler
        result.shouldBeEmpty()
    }


    @Test
    fun `build() with HOME type sets TYPE_HOME`() {
        val result = ImBuilder(Uri.EMPTY, null, Contact().apply {
            impps += LabeledProperty(Impp.xmpp("jabber@example.com").apply {
                types.add(ImppType.HOME)
            })
        }, false).build()

        result[0].values[CommonDataKinds.Im.TYPE] shouldBe CommonDataKinds.Im.TYPE_HOME
    }

    @Test
    fun `build() with type not in Android sets TYPE_OTHER`() {
        // some vCard type that is not supported by Android
        val result = ImBuilder(Uri.EMPTY, null, Contact().apply {
            impps += LabeledProperty(Impp.xmpp("jabber@example.com").apply {
                types.add(ImppType.MOBILE)
            })
        }, false).build()

        result[0].values[CommonDataKinds.Im.TYPE] shouldBe CommonDataKinds.Im.TYPE_OTHER
    }

    @Test
    fun `build() with WORK type sets TYPE_WORK`() {
        val result = ImBuilder(Uri.EMPTY, null, Contact().apply {
            impps += LabeledProperty(Impp.xmpp("jabber@example.com").apply {
                types.add(ImppType.WORK)
            })
        }, false).build()

        result[0].values[CommonDataKinds.Im.TYPE] shouldBe CommonDataKinds.Im.TYPE_WORK
    }

}