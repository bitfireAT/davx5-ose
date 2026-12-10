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
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.maps.shouldContainAll
import io.kotest.matchers.shouldBe
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class WebsiteBuilderTest {

    @Test
    fun `build() without URLs returns no rows`() {
        val result = WebsiteBuilder(Uri.EMPTY, null, Contact(), false).build()

        result.shouldBeEmpty()
    }


    @Test
    fun `build() with empty URL returns no rows`() {
        val result = WebsiteBuilder(Uri.EMPTY, null, Contact().apply {
            urls += LabeledProperty(Url(""))
        }, false).build()

        result.shouldBeEmpty()
    }

    @Test
    fun `build() with URL sets URL`() {
        val result = WebsiteBuilder(Uri.EMPTY, null, Contact().apply {
            urls += LabeledProperty(Url("https://example.com"))
        }, false).build()

        result[0].values[CommonDataKinds.Website.URL] shouldBe "https://example.com"
    }


    @Test
    fun `build() with label sets TYPE_CUSTOM and LABEL`() {
        val result = WebsiteBuilder(Uri.EMPTY, null, Contact().apply {
            urls += LabeledProperty(Url("https://example.com"), "Label")
        }, false).build()

        result[0].values shouldContainAll mapOf(
            CommonDataKinds.Website.TYPE to CommonDataKinds.Im.TYPE_CUSTOM,
            CommonDataKinds.Website.LABEL to "Label"
        )
    }


    @Test
    fun `build() sets MIMETYPE`() {
        val result = WebsiteBuilder(Uri.EMPTY, null, Contact().apply {
            urls += LabeledProperty(Url("https://example.com"))
        }, false).build()

        result[0].values[CommonDataKinds.Website.MIMETYPE] shouldBe CommonDataKinds.Website.CONTENT_ITEM_TYPE
    }


    @Test
    fun `build() with blog type sets TYPE_BLOG`() {
        val result = WebsiteBuilder(Uri.EMPTY, null, Contact().apply {
            urls += LabeledProperty(Url("https://example.com").apply {
                type = CustomType.Url.TYPE_BLOG
            })
        }, false).build()

        result[0].values[CommonDataKinds.Im.TYPE] shouldBe CommonDataKinds.Website.TYPE_BLOG
    }

    @Test
    fun `build() with FTP type sets TYPE_FTP`() {
        val result = WebsiteBuilder(Uri.EMPTY, null, Contact().apply {
            urls += LabeledProperty(Url("ftps://example.com").apply {
                type = CustomType.Url.TYPE_FTP
            })
        }, false).build()

        result[0].values[CommonDataKinds.Im.TYPE] shouldBe CommonDataKinds.Website.TYPE_FTP
    }

    @Test
    fun `build() with HOME type sets TYPE_HOME`() {
        val result = WebsiteBuilder(Uri.EMPTY, null, Contact().apply {
            urls += LabeledProperty(Url("https://example.com").apply {
                type = CustomType.HOME
            })
        }, false).build()

        result[0].values[CommonDataKinds.Im.TYPE] shouldBe CommonDataKinds.Website.TYPE_HOME
    }

    @Test
    fun `build() with homepage type sets TYPE_HOMEPAGE`() {
        val result = WebsiteBuilder(Uri.EMPTY, null, Contact().apply {
            urls += LabeledProperty(Url("https://example.com").apply {
                type = CustomType.Url.TYPE_HOMEPAGE
            })
        }, false).build()

        result[0].values[CommonDataKinds.Im.TYPE] shouldBe CommonDataKinds.Website.TYPE_HOMEPAGE
    }

    @Test
    fun `build() without type sets TYPE_OTHER`() {
        val result = WebsiteBuilder(Uri.EMPTY, null, Contact().apply {
            urls += LabeledProperty(Url("ftps://example.com"))
        }, false).build()

        result[0].values[CommonDataKinds.Im.TYPE] shouldBe CommonDataKinds.Website.TYPE_OTHER
    }

    @Test
    fun `build() with profile type sets TYPE_PROFILE`() {
        val result = WebsiteBuilder(Uri.EMPTY, null, Contact().apply {
            urls += LabeledProperty(Url("https://example.com").apply {
                type = CustomType.Url.TYPE_PROFILE
            })
        }, false).build()

        result[0].values[CommonDataKinds.Im.TYPE] shouldBe CommonDataKinds.Website.TYPE_PROFILE
    }

    @Test
    fun `build() with WORK type sets TYPE_WORK`() {
        val result = WebsiteBuilder(Uri.EMPTY, null, Contact().apply {
            urls += LabeledProperty(Url("https://example.com").apply {
                type = CustomType.WORK
            })
        }, false).build()

        result[0].values[CommonDataKinds.Im.TYPE] shouldBe CommonDataKinds.Website.TYPE_WORK
    }

}