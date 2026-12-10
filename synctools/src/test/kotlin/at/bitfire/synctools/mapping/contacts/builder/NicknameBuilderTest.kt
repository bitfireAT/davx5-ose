/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.mapping.contacts.builder

import android.net.Uri
import android.provider.ContactsContract.CommonDataKinds
import at.bitfire.synctools.mapping.contacts.Contact
import at.bitfire.synctools.mapping.contacts.LabeledProperty
import at.bitfire.synctools.vcard.property.CustomType
import ezvcard.property.Nickname
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldBeSingle
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.maps.shouldContainAll
import io.kotest.matchers.shouldBe
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class NicknameBuilderTest {

    @Test
    fun `build() without nickname returns no rows`() {
        val result = NicknameBuilder(Uri.EMPTY, null, Contact(), false).build()

        result.shouldBeEmpty()
    }


    @Test
    fun `build() with label sets TYPE_CUSTOM and LABEL`() {
        val c = Contact().apply {
            nickName = LabeledProperty(Nickname().apply {
                values.add("Nick 1")
                type = CustomType.Nickname.SHORT_NAME       // will be ignored because there's a label
            }, "Label 1")
        }

        val result = NicknameBuilder(Uri.EMPTY, null, c, false).build()

        result.shouldBeSingle().values shouldContainAll mapOf(
            CommonDataKinds.Nickname.NAME to "Nick 1",
            CommonDataKinds.Nickname.TYPE to CommonDataKinds.Nickname.TYPE_CUSTOM,
            CommonDataKinds.Nickname.LABEL to "Label 1"
        )
    }


    @Test
    fun `build() sets MIMETYPE`() {
        val c = Contact().apply {
            nickName = LabeledProperty(Nickname().apply {
                values.add("Name 1")
            })
        }

        val result = NicknameBuilder(Uri.EMPTY, null, c, false).build()

        result[0].values[CommonDataKinds.Nickname.MIMETYPE] shouldBe CommonDataKinds.Nickname.CONTENT_ITEM_TYPE
    }


    @Test
    fun `build() with INITIALS type sets TYPE_INITIALS`() {
        val c = Contact().apply {
            nickName = LabeledProperty(Nickname().apply {
                values.add("N1")
                type = CustomType.Nickname.INITIALS
            })
        }

        val result = NicknameBuilder(Uri.EMPTY, null, c, false).build()

        result.shouldBeSingle().values shouldContainAll mapOf(
            CommonDataKinds.Nickname.NAME to "N1",
            CommonDataKinds.Nickname.TYPE to CommonDataKinds.Nickname.TYPE_INITIALS
        )
    }

    @Test
    fun `build() with MAIDEN_NAME type sets TYPE_MAIDEN_NAME`() {
        val c = Contact().apply {
            nickName = LabeledProperty(Nickname().apply {
                values.add("Mai Den")
                type = CustomType.Nickname.MAIDEN_NAME
            })
        }

        val result = NicknameBuilder(Uri.EMPTY, null, c, false).build()

        result.shouldBeSingle().values shouldContainAll mapOf(
            CommonDataKinds.Nickname.NAME to "Mai Den",
            CommonDataKinds.Nickname.TYPE to CommonDataKinds.Nickname.TYPE_MAIDEN_NAME
        )
    }

    @Test
    fun `build() with SHORT_NAME type sets TYPE_SHORT_NAME`() {
        val c = Contact().apply {
            nickName = LabeledProperty(Nickname().apply {
                values.add("Short Name")
                type = CustomType.Nickname.SHORT_NAME
            })
        }

        val result = NicknameBuilder(Uri.EMPTY, null, c, false).build()

        result.shouldBeSingle().values shouldContainAll mapOf(
            CommonDataKinds.Nickname.NAME to "Short Name",
            CommonDataKinds.Nickname.TYPE to CommonDataKinds.Nickname.TYPE_SHORT_NAME
        )
    }


    @Test
    fun `build() with two values returns two rows`() {
        val c = Contact().apply {
            nickName = LabeledProperty(Nickname().apply {
                values.add("Nick 1")
                values.add("Nick 2")
            })
        }

        val result = NicknameBuilder(Uri.EMPTY, null, c, false).build()

        result shouldHaveSize 2
        result[0].values[CommonDataKinds.Nickname.NAME] shouldBe "Nick 1"
        result[1].values[CommonDataKinds.Nickname.NAME] shouldBe "Nick 2"
    }

}