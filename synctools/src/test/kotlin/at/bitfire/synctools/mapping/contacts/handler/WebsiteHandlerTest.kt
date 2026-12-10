/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.mapping.contacts.handler

import android.content.ContentValues
import android.provider.ContactsContract.CommonDataKinds.Website
import at.bitfire.synctools.mapping.contacts.Contact
import at.bitfire.synctools.vcard.property.CustomType
import io.kotest.assertions.assertSoftly
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class WebsiteHandlerTest {

    @Test
    fun `handle() with empty URL adds no URL`() {
        val contact = Contact()
        WebsiteHandler.handle(ContentValues().apply {
            putNull(Website.URL)
        }, contact)
        contact.urls.shouldBeEmpty()
    }

    @Test
    fun `handle() with URL adds URL`() {
        val contact = Contact()
        WebsiteHandler.handle(ContentValues().apply {
            put(Website.URL, "https://example.com")
        }, contact)
        contact.urls[0].property.value shouldBe "https://example.com"
    }


    @Test
    fun `handle() with TYPE_BLOG sets blog type`() {
        val contact = Contact()
        WebsiteHandler.handle(ContentValues().apply {
            put(Website.URL, "https://example.com")
            put(Website.TYPE, Website.TYPE_BLOG)
        }, contact)
        contact.urls[0].property.type shouldBe CustomType.Url.TYPE_BLOG
    }

    @Test
    fun `handle() with TYPE_CUSTOM with label sets label`() {
        val contact = Contact()
        WebsiteHandler.handle(ContentValues().apply {
            put(Website.URL, "https://example.com")
            put(Website.TYPE, Website.TYPE_CUSTOM)
            put(Website.LABEL, "Label")
        }, contact)
        assertSoftly(contact.urls[0]) {
            property.type.shouldBeNull()
            label shouldBe "Label"
        }
    }

    @Test
    fun `handle() with TYPE_CUSTOM without label sets no type`() {
        val contact = Contact()
        WebsiteHandler.handle(ContentValues().apply {
            put(Website.URL, "https://example.com")
            put(Website.TYPE, Website.TYPE_CUSTOM)
        }, contact)
        contact.urls[0].property.type.shouldBeNull()
    }

    @Test
    fun `handle() with TYPE_FTP sets FTP type`() {
        val contact = Contact()
        WebsiteHandler.handle(ContentValues().apply {
            put(Website.URL, "https://example.com")
            put(Website.TYPE, Website.TYPE_FTP)
        }, contact)
        contact.urls[0].property.type shouldBe CustomType.Url.TYPE_FTP
    }

    @Test
    fun `handle() with TYPE_HOME sets HOME type`() {
        val contact = Contact()
        WebsiteHandler.handle(ContentValues().apply {
            put(Website.URL, "https://example.com")
            put(Website.TYPE, Website.TYPE_HOME)
        }, contact)
        contact.urls[0].property.type shouldBe CustomType.HOME
    }

    @Test
    fun `handle() with TYPE_HOMEPAGE sets homepage type`() {
        val contact = Contact()
        WebsiteHandler.handle(ContentValues().apply {
            put(Website.URL, "https://example.com")
            put(Website.TYPE, Website.TYPE_HOMEPAGE)
        }, contact)
        contact.urls[0].property.type shouldBe CustomType.Url.TYPE_HOMEPAGE
    }

    @Test
    fun `handle() with TYPE_PROFILE sets profile type`() {
        val contact = Contact()
        WebsiteHandler.handle(ContentValues().apply {
            put(Website.URL, "https://example.com")
            put(Website.TYPE, Website.TYPE_PROFILE)
        }, contact)
        contact.urls[0].property.type shouldBe CustomType.Url.TYPE_PROFILE
    }

    @Test
    fun `handle() with TYPE_WORK sets WORK type`() {
        val contact = Contact()
        WebsiteHandler.handle(ContentValues().apply {
            put(Website.URL, "https://example.com")
            put(Website.TYPE, Website.TYPE_WORK)
        }, contact)
        contact.urls[0].property.type shouldBe CustomType.WORK
    }

}