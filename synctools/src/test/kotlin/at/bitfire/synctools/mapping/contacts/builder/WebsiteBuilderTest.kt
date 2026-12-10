/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.mapping.contacts.builder

import android.net.Uri
import android.provider.ContactsContract.CommonDataKinds
import at.bitfire.synctools.mapping.contacts.Contact
import at.bitfire.synctools.mapping.contacts.LabeledProperty
import at.bitfire.synctools.vcard.property.CustomType
import ezvcard.property.Url
import io.kotest.assertions.assertSoftly
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class WebsiteBuilderTest {

    @Test
    fun `build() without URLs returns no rows`() {
        WebsiteBuilder(Uri.EMPTY, null, Contact(), false).build().also { result ->
            result.shouldBeEmpty()
        }
    }


    @Test
    fun `build() with empty URL returns no rows`() {
        WebsiteBuilder(Uri.EMPTY, null, Contact().apply {
            urls += LabeledProperty(Url(""))
        }, false).build().also { result ->
            result.shouldBeEmpty()
        }
    }

    @Test
    fun `build() with URL sets URL`() {
        WebsiteBuilder(Uri.EMPTY, null, Contact().apply {
            urls += LabeledProperty(Url("https://example.com"))
        }, false).build().also { result ->
            result[0].values[CommonDataKinds.Website.URL] shouldBe "https://example.com"
        }
    }


    @Test
    fun `build() with label sets TYPE_CUSTOM and LABEL`() {
        WebsiteBuilder(Uri.EMPTY, null, Contact().apply {
            urls += LabeledProperty(Url("https://example.com"), "Label")
        }, false).build().also { result ->
            assertSoftly(result[0].values) {
                get(CommonDataKinds.Website.TYPE) shouldBe CommonDataKinds.Im.TYPE_CUSTOM
                get(CommonDataKinds.Website.LABEL) shouldBe "Label"
            }
        }
    }


    @Test
    fun `build() sets MIMETYPE`() {
        WebsiteBuilder(Uri.EMPTY, null, Contact().apply {
            urls += LabeledProperty(Url("https://example.com"))
        }, false).build().also { result ->
            result[0].values[CommonDataKinds.Website.MIMETYPE] shouldBe CommonDataKinds.Website.CONTENT_ITEM_TYPE
        }
    }


    @Test
    fun `build() with blog type sets TYPE_BLOG`() {
        WebsiteBuilder(Uri.EMPTY, null, Contact().apply {
            urls += LabeledProperty(Url("https://example.com").apply {
                type = CustomType.Url.TYPE_BLOG
            })
        }, false).build().also { result ->
            result[0].values[CommonDataKinds.Im.TYPE] shouldBe CommonDataKinds.Website.TYPE_BLOG
        }
    }

    @Test
    fun `build() with FTP type sets TYPE_FTP`() {
        WebsiteBuilder(Uri.EMPTY, null, Contact().apply {
            urls += LabeledProperty(Url("ftps://example.com").apply {
                type = CustomType.Url.TYPE_FTP
            })
        }, false).build().also { result ->
            result[0].values[CommonDataKinds.Im.TYPE] shouldBe CommonDataKinds.Website.TYPE_FTP
        }
    }

    @Test
    fun `build() with HOME type sets TYPE_HOME`() {
        WebsiteBuilder(Uri.EMPTY, null, Contact().apply {
            urls += LabeledProperty(Url("https://example.com").apply {
                type = CustomType.HOME
            })
        }, false).build().also { result ->
            result[0].values[CommonDataKinds.Im.TYPE] shouldBe CommonDataKinds.Website.TYPE_HOME
        }
    }

    @Test
    fun `build() with homepage type sets TYPE_HOMEPAGE`() {
        WebsiteBuilder(Uri.EMPTY, null, Contact().apply {
            urls += LabeledProperty(Url("https://example.com").apply {
                type = CustomType.Url.TYPE_HOMEPAGE
            })
        }, false).build().also { result ->
            result[0].values[CommonDataKinds.Im.TYPE] shouldBe CommonDataKinds.Website.TYPE_HOMEPAGE
        }
    }

    @Test
    fun `build() without type sets TYPE_OTHER`() {
        WebsiteBuilder(Uri.EMPTY, null, Contact().apply {
            urls += LabeledProperty(Url("ftps://example.com"))
        }, false).build().also { result ->
            result[0].values[CommonDataKinds.Im.TYPE] shouldBe CommonDataKinds.Website.TYPE_OTHER
        }
    }

    @Test
    fun `build() with profile type sets TYPE_PROFILE`() {
        WebsiteBuilder(Uri.EMPTY, null, Contact().apply {
            urls += LabeledProperty(Url("https://example.com").apply {
                type = CustomType.Url.TYPE_PROFILE
            })
        }, false).build().also { result ->
            result[0].values[CommonDataKinds.Im.TYPE] shouldBe CommonDataKinds.Website.TYPE_PROFILE
        }
    }

    @Test
    fun `build() with WORK type sets TYPE_WORK`() {
        WebsiteBuilder(Uri.EMPTY, null, Contact().apply {
            urls += LabeledProperty(Url("https://example.com").apply {
                type = CustomType.WORK
            })
        }, false).build().also { result ->
            result[0].values[CommonDataKinds.Im.TYPE] shouldBe CommonDataKinds.Website.TYPE_WORK
        }
    }

}