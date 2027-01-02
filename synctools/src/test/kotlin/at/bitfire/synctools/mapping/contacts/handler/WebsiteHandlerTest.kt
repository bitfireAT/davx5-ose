/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.mapping.contacts.handler

import android.content.ContentValues
import android.provider.ContactsContract.CommonDataKinds.Website
import at.bitfire.synctools.mapping.contacts.Contact
import at.bitfire.synctools.vcard.property.CustomType
import ezvcard.parameter.UrlType
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class WebsiteHandlerTest {

    @Test
    fun `handle() without URL does not add a URL`() {
        val contact = Contact()

        WebsiteHandler.handle(ContentValues().apply {
            putNull(Website.URL)
        }, contact)

        contact.urls.shouldBeEmpty()
    }

    @Test
    fun `handle() sets URL value`() {
        val contact = Contact()

        WebsiteHandler.handle(ContentValues().apply {
            put(Website.URL, "https://example.com")
        }, contact)

        contact.urls[0].property.value shouldBe "https://example.com"
    }

    @Test
    fun `handle() maps type blog`() {
        val contact = Contact()

        WebsiteHandler.handle(ContentValues().apply {
            put(Website.URL, "https://example.com")
            put(Website.TYPE, Website.TYPE_BLOG)
        }, contact)

        contact.urls[0].property.type shouldBe CustomType.Url.TYPE_BLOG
    }

    @Test
    fun `handle() with custom type and label sets label only`() {
        val contact = Contact()

        WebsiteHandler.handle(ContentValues().apply {
            put(Website.URL, "https://example.com")
            put(Website.TYPE, Website.TYPE_CUSTOM)
            put(Website.LABEL, "Label")
        }, contact)

        contact.urls[0].property.type.shouldBeNull()
        contact.urls[0].label shouldBe "Label"
    }

    @Test
    fun `handle() with custom type and without label sets nothing`() {
        val contact = Contact()

        WebsiteHandler.handle(ContentValues().apply {
            put(Website.URL, "https://example.com")
            put(Website.TYPE, Website.TYPE_CUSTOM)
        }, contact)

        contact.urls[0].property.type.shouldBeNull()
    }

    @Test
    fun `handle() maps type ftp`() {
        val contact = Contact()

        WebsiteHandler.handle(ContentValues().apply {
            put(Website.URL, "https://example.com")
            put(Website.TYPE, Website.TYPE_FTP)
        }, contact)

        contact.urls[0].property.type shouldBe CustomType.Url.TYPE_FTP
    }

    @Test
    fun `handle() maps type home`() {
        val contact = Contact()

        WebsiteHandler.handle(ContentValues().apply {
            put(Website.URL, "https://example.com")
            put(Website.TYPE, Website.TYPE_HOME)
        }, contact)

        contact.urls[0].property.type shouldBe UrlType.HOME
    }

    @Test
    fun `handle() maps type homepage`() {
        val contact = Contact()

        WebsiteHandler.handle(ContentValues().apply {
            put(Website.URL, "https://example.com")
            put(Website.TYPE, Website.TYPE_HOMEPAGE)
        }, contact)

        contact.urls[0].property.type shouldBe CustomType.Url.TYPE_HOMEPAGE
    }

    @Test
    fun `handle() maps type profile`() {
        val contact = Contact()

        WebsiteHandler.handle(ContentValues().apply {
            put(Website.URL, "https://example.com")
            put(Website.TYPE, Website.TYPE_PROFILE)
        }, contact)

        contact.urls[0].property.type shouldBe CustomType.Url.TYPE_PROFILE
    }

    @Test
    fun `handle() maps type work`() {
        val contact = Contact()

        WebsiteHandler.handle(ContentValues().apply {
            put(Website.URL, "https://example.com")
            put(Website.TYPE, Website.TYPE_WORK)
        }, contact)

        contact.urls[0].property.type shouldBe UrlType.WORK
    }

}
