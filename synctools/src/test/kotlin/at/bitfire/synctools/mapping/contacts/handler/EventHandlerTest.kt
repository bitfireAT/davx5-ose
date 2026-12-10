/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.mapping.contacts.handler

import android.content.ContentValues
import android.provider.ContactsContract.CommonDataKinds.Event
import at.bitfire.synctools.mapping.contacts.Contact
import ezvcard.util.PartialDate
import io.kotest.assertions.assertSoftly
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldNotBeEmpty
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneOffset

@RunWith(RobolectricTestRunner::class)
class EventHandlerTest {

    // Tested date formats are as provided by Android AOSP Contacts App
    // https://android.googlesource.com/platform/packages/apps/Contacts/+/refs/tags/android-13.0.0_r49/src/com/android/contacts/util/CommonDateUtils.java

    @Test
    fun `handle() with empty START_DATE adds no date`() {
        val contact = Contact()
        EventHandler.handle(ContentValues().apply {
            putNull(Event.START_DATE)
        }, contact)
        assertSoftly(contact) {
            anniversary.shouldBeNull()
            birthDay.shouldBeNull()
            customDates.shouldBeEmpty()
        }
    }

    @Test
    fun `handle() with START_DATE in FULL_DATE_FORMAT`() {
        val contact = Contact()
        EventHandler.handle(ContentValues().apply {
            put(Event.START_DATE, "1984-08-20")
        }, contact)
        contact.customDates[0].property.date shouldBe LocalDate.of(1984, 8,  20)
    }

    @Test
    fun `handle() with START_DATE in DATE_AND_TIME_FORMAT`() {
        val contact = Contact()
        EventHandler.handle(ContentValues().apply {
            put(Event.START_DATE, "1953-10-15T23:10:12.345Z")
        }, contact)
        contact.customDates[0].property.date shouldBe OffsetDateTime.of(1953, 10,  15, 23, 10, 12, 345_000_000, ZoneOffset.UTC)
    }

    @Test
    fun `handle() with START_DATE in NO_YEAR_DATE_FORMAT`() {
        val contact = Contact()
        EventHandler.handle(ContentValues().apply {
            put(Event.START_DATE, "--08-20")
        }, contact)
        contact.customDates[0].property.partialDate shouldBe PartialDate.parse("--0820")
    }

    @Test
    fun `handle() with START_DATE in NO_YEAR_DATE_AND_TIME_FORMAT`() {
        val contact = Contact()
        EventHandler.handle(ContentValues().apply {
            put(Event.START_DATE, "--08-20T23:10:12.345Z")
        }, contact)
        // Note that nanoseconds are stripped in PartialDate
        contact.customDates[0].property.partialDate shouldBe PartialDate.builder().month(8).date(20).hour(23).minute(10).second(12).offset(ZoneOffset.UTC).build()
    }


    @Test
    fun `handle() with TYPE_ANNIVERSARY sets anniversary`() {
        val contact = Contact()
        EventHandler.handle(ContentValues().apply {
            put(Event.START_DATE, "--08-20")
            put(Event.TYPE, Event.TYPE_ANNIVERSARY)
        }, contact)
        assertSoftly(contact) {
            anniversary.shouldNotBeNull()
            birthDay.shouldBeNull()
            customDates.shouldBeEmpty()
        }
    }

    @Test
    fun `handle() with TYPE_BIRTHDAY sets birthday`() {
        val contact = Contact()
        EventHandler.handle(ContentValues().apply {
            put(Event.START_DATE, "--08-20")
            put(Event.TYPE, Event.TYPE_BIRTHDAY)
        }, contact)
        assertSoftly(contact) {
            anniversary.shouldBeNull()
            birthDay.shouldNotBeNull()
            customDates.shouldBeEmpty()
        }
    }

    @Test
    fun `handle() with TYPE_CUSTOM and label adds custom date with label`() {
        val contact = Contact()
        EventHandler.handle(ContentValues().apply {
            put(Event.START_DATE, "--08-20")
            put(Event.TYPE, Event.TYPE_CUSTOM)
            put(Event.LABEL, "Label 1")
        }, contact)
        assertSoftly(contact) {
            anniversary.shouldBeNull()
            birthDay.shouldBeNull()
            customDates.shouldNotBeEmpty()
            customDates[0].label shouldBe "Label 1"
        }
    }

    @Test
    fun `handle() with TYPE_OTHER adds custom date`() {
        val contact = Contact()
        EventHandler.handle(ContentValues().apply {
            put(Event.START_DATE, "--08-20")
            put(Event.TYPE, Event.TYPE_OTHER)
        }, contact)
        assertSoftly(contact) {
            anniversary.shouldBeNull()
            birthDay.shouldBeNull()
            customDates.shouldNotBeEmpty()
        }
    }


    // test parser methods

    @Test
    fun `parseFullDate() with ISO_DATE_AND_TIME_FORMAT returns OffsetDateTime`() {
        EventHandler.parseFullDate("1953-10-15T23:10:00Z") shouldBe OffsetDateTime.of(1953, 10,  15, 23, 10, 0, 0, ZoneOffset.UTC)
    }

    @Test
    fun `parseFullDate() with FULL_DATE_FORMAT returns LocalDate`() {
        EventHandler.parseFullDate("1953-10-15") shouldBe LocalDate.of(1953, 10,  15)
    }


    @Test
    fun `parsePartialDate() with NO_YEAR_DATE_FORMAT`() {
        EventHandler.parsePartialDate("--10-15") shouldBe PartialDate.builder().month(10).date(15).build()
    }

    @Test
    fun `parsePartialDate() with NO_YEAR_DATE_AND_TIME_FORMAT strips nanoseconds`() {
        // Partial date does not support nanoseconds, so they will be removed
        EventHandler.parsePartialDate("--08-20T23:10:12.345Z") shouldBe PartialDate.builder().month(8).date(20).hour(23).minute(10).second(12).offset(ZoneOffset.UTC).build()
    }

}