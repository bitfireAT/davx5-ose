/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.mapping.contacts.builder

import android.net.Uri
import android.provider.ContactsContract.CommonDataKinds.Website
import at.bitfire.synctools.mapping.contacts.Contact
import at.bitfire.synctools.mapping.contacts.LabeledProperty
import at.bitfire.synctools.vcard.property.CustomType
import ezvcard.parameter.UrlType
import ezvcard.property.Url
import io.kotest.matchers.shouldBe
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class WebsiteBuilderTest {

    @Test
    fun `build() without URLs does not add data rows`() {
        val contact = Contact()

        val result = WebsiteBuilder(Uri.EMPTY, null, contact, false).build()

        result.size shouldBe 0
    }

    @Test
    fun `build() with empty URL does not add a data row`() {
        val contact = Contact().apply {
            urls += LabeledProperty(Url(""))
        }

        val result = WebsiteBuilder(Uri.EMPTY, null, contact, false).build()

        result.size shouldBe 0
    }

    @Test
    fun `build() sets URL value`() {
        val contact = Contact().apply {
            urls += LabeledProperty(Url("https://example.com"))
        }

        val result = WebsiteBuilder(Uri.EMPTY, null, contact, false).build()

        result[0].values[Website.URL] shouldBe "https://example.com"
    }

    @Test
    fun `build() with label sets custom type and label`() {
        val contact = Contact().apply {
            urls += LabeledProperty(Url("https://example.com"), "Label")
        }

        val result = WebsiteBuilder(Uri.EMPTY, null, contact, false).build()

        result[0].values[Website.TYPE] shouldBe Website.TYPE_CUSTOM
        result[0].values[Website.LABEL] shouldBe "Label"
    }

    @Test
    fun `build() sets MIME type`() {
        val contact = Contact().apply {
            urls += LabeledProperty(Url("https://example.com"))
        }

        val result = WebsiteBuilder(Uri.EMPTY, null, contact, false).build()

        result[0].values[Website.MIMETYPE] shouldBe Website.CONTENT_ITEM_TYPE
    }

    @Test
    fun `build() maps type blog`() {
        val contact = Contact().apply {
            urls += LabeledProperty(Url("https://example.com").apply {
                type = CustomType.Url.TYPE_BLOG
            })
        }

        val result = WebsiteBuilder(Uri.EMPTY, null, contact, false).build()

        result[0].values[Website.TYPE] shouldBe Website.TYPE_BLOG
    }

    @Test
    fun `build() maps type ftp`() {
        val contact = Contact().apply {
            urls += LabeledProperty(Url("ftps://example.com").apply {
                type = CustomType.Url.TYPE_FTP
            })
        }

        val result = WebsiteBuilder(Uri.EMPTY, null, contact, false).build()

        result[0].values[Website.TYPE] shouldBe Website.TYPE_FTP
    }

    @Test
    fun `build() maps type home`() {
        val contact = Contact().apply {
            urls += LabeledProperty(Url("https://example.com").apply {
                type = UrlType.HOME
            })
        }

        val result = WebsiteBuilder(Uri.EMPTY, null, contact, false).build()

        result[0].values[Website.TYPE] shouldBe Website.TYPE_HOME
    }

    @Test
    fun `build() maps type homepage`() {
        val contact = Contact().apply {
            urls += LabeledProperty(Url("https://example.com").apply {
                type = CustomType.Url.TYPE_HOMEPAGE
            })
        }

        val result = WebsiteBuilder(Uri.EMPTY, null, contact, false).build()

        result[0].values[Website.TYPE] shouldBe Website.TYPE_HOMEPAGE
    }

    @Test
    fun `build() without type maps to other`() {
        val contact = Contact().apply {
            urls += LabeledProperty(Url("ftps://example.com"))
        }

        val result = WebsiteBuilder(Uri.EMPTY, null, contact, false).build()

        result[0].values[Website.TYPE] shouldBe Website.TYPE_OTHER
    }

    @Test
    fun `build() maps type profile`() {
        val contact = Contact().apply {
            urls += LabeledProperty(Url("https://example.com").apply {
                type = CustomType.Url.TYPE_PROFILE
            })
        }

        val result = WebsiteBuilder(Uri.EMPTY, null, contact, false).build()

        result[0].values[Website.TYPE] shouldBe Website.TYPE_PROFILE
    }

    @Test
    fun `build() maps type work`() {
        val contact = Contact().apply {
            urls += LabeledProperty(Url("https://example.com").apply {
                type = UrlType.WORK
            })
        }

        val result = WebsiteBuilder(Uri.EMPTY, null, contact, false).build()

        result[0].values[Website.TYPE] shouldBe Website.TYPE_WORK
    }

}
