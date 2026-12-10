/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.mapping.contacts.builder

import android.net.Uri
import android.provider.ContactsContract.CommonDataKinds
import at.bitfire.synctools.mapping.contacts.Contact
import at.bitfire.synctools.mapping.contacts.LabeledProperty
import at.bitfire.synctools.vcard.property.CustomType
import ezvcard.parameter.EmailType
import ezvcard.property.Email
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldBeSingle
import io.kotest.matchers.shouldBe
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class EmailBuilderTest {

    @Test
    fun `build() without emails returns no rows`() {
        EmailBuilder(Uri.EMPTY, null, Contact(), false).build().also { result ->
            result.shouldBeEmpty()
        }
    }


    @Test
    fun `build() with address sets ADDRESS`() {
        EmailBuilder(Uri.EMPTY, null, Contact().apply {
            emails += LabeledProperty(Email("test@example.com"))
        }, false).build().also { result ->
            result.shouldBeSingle().values[CommonDataKinds.Email.ADDRESS] shouldBe "test@example.com"
        }
    }

    @Test
    fun `build() with blank address returns no rows`() {
        EmailBuilder(Uri.EMPTY, null, Contact().apply {
            emails += LabeledProperty(Email(""))
        }, false).build().also { result ->
            result.shouldBeEmpty()
        }
    }


    @Test
    fun `build() with label sets LABEL`() {
        EmailBuilder(Uri.EMPTY, null, Contact().apply {
            emails += LabeledProperty(Email("test@example.com"), "Label")
        }, false).build().also { result ->
            result[0].values[CommonDataKinds.Email.LABEL] shouldBe "Label"
        }
    }


    @Test
    fun `build() sets MIMETYPE`() {
        EmailBuilder(Uri.EMPTY, null, Contact().apply {
            emails += LabeledProperty(Email("test@example.com"))
        }, false).build().also { result ->
            result[0].values[CommonDataKinds.Email.MIMETYPE] shouldBe CommonDataKinds.Email.CONTENT_ITEM_TYPE
        }
    }


    @Test
    fun `build() without pref sets IS_PRIMARY=0`() {
        EmailBuilder(Uri.EMPTY, null, Contact().apply {
            emails += LabeledProperty(Email("test@example.com"))
        }, false).build().also { result ->
            result[0].values[CommonDataKinds.Email.IS_PRIMARY] shouldBe 0
        }
    }

    @Test
    fun `build() with pref=1 sets IS_PRIMARY=1`() {
        EmailBuilder(Uri.EMPTY, null, Contact().apply {
            emails += LabeledProperty(Email("test@example.com").apply {
                pref = 1
            })
        }, false).build().also { result ->
            result[0].values[CommonDataKinds.Email.IS_PRIMARY] shouldBe 1
        }
    }


    @Test
    fun `build() with HOME type sets TYPE_HOME`() {
        EmailBuilder(Uri.EMPTY, null, Contact().apply {
            emails += LabeledProperty(Email("test@example.com").apply {
                types.add(EmailType.HOME)
            })
        }, false).build().also { result ->
            result[0].values[CommonDataKinds.Email.TYPE] shouldBe CommonDataKinds.Email.TYPE_HOME
        }
    }

    @Test
    fun `build() with MOBILE type sets TYPE_MOBILE`() {
        EmailBuilder(Uri.EMPTY, null, Contact().apply {
            emails += LabeledProperty(Email("test@example.com").apply {
                types.add(CustomType.Email.MOBILE)
            })
        }, false).build().also { result ->
            result[0].values[CommonDataKinds.Email.TYPE] shouldBe CommonDataKinds.Email.TYPE_MOBILE
        }
    }

    @Test
    fun `build() with WORK type sets TYPE_WORK`() {
        EmailBuilder(Uri.EMPTY, null, Contact().apply {
            emails += LabeledProperty(Email("test@example.com").apply {
                types.add(EmailType.WORK)
            })
        }, false).build().also { result ->
            result[0].values[CommonDataKinds.Email.TYPE] shouldBe CommonDataKinds.Email.TYPE_WORK
        }
    }

}