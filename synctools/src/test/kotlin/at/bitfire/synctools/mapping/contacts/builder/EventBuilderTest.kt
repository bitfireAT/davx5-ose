/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.mapping.contacts.builder

import android.net.Uri
import android.provider.ContactsContract.CommonDataKinds
import at.bitfire.synctools.mapping.contacts.Contact
import at.bitfire.synctools.mapping.contacts.LabeledProperty
import at.bitfire.synctools.vcard.property.XAbDate
import ezvcard.property.Anniversary
import ezvcard.property.Birthday
import ezvcard.util.PartialDate
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldBeSingle
import io.kotest.matchers.maps.shouldContainAll
import io.kotest.matchers.shouldBe
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneOffset

@RunWith(RobolectricTestRunner::class)
class EventBuilderTest {

    @Test
    fun `build() without dates returns no rows`() {
        val result = EventBuilder(Uri.EMPTY, null, Contact(), false).build()

        result.shouldBeEmpty()
    }


    @Test
    fun `build() with Instant sets START_DATE`() {
        val result = EventBuilder(Uri.EMPTY, null, Contact().apply {
            anniversary = Anniversary(Instant.ofEpochSecond(1683924316))
        }, false).build()

        result.shouldBeSingle().values[CommonDataKinds.Event.START_DATE] shouldBe "2023-05-12T20:45:16.000Z"
    }

    @Test
    fun `build() with LocalDate sets START_DATE`() {
        val result = EventBuilder(Uri.EMPTY, null, Contact().apply {
            anniversary = Anniversary(
                LocalDate.of(1984, 8, 20)
            )
        }, false).build()

        result.shouldBeSingle().values[CommonDataKinds.Event.START_DATE] shouldBe "1984-08-20"
    }

    @Test
    fun `build() with LocalDateTime sets START_DATE`() {
        val result = EventBuilder(Uri.EMPTY, null, Contact().apply {
            anniversary = Anniversary(
                LocalDateTime.of(1984, 8, 20, 12, 30, 51)
            )
        }, false).build()

        result.shouldBeSingle().values[CommonDataKinds.Event.START_DATE] shouldBe "1984-08-20T12:30:51.000Z"
    }

    @Test
    fun `build() with OffsetDateTime sets START_DATE in UTC`() {
        val result = EventBuilder(Uri.EMPTY, null, Contact().apply {
            birthDay = Birthday(
                OffsetDateTime.of(1984, 7, 20, 0, 0, 0, 0, ZoneOffset.ofHours(1))
            )
        }, false).build()

        result[0].values[CommonDataKinds.Event.START_DATE] shouldBe "1984-07-19T23:00:00.000Z"
    }


    @Test
    fun `build() with PartialDate without year sets START_DATE`() {
        val result = EventBuilder(Uri.EMPTY, null, Contact().apply {
            anniversary = Anniversary(PartialDate.builder()
                .date(20)
                .month(8)
                .build())
        }, true).build()

        result.shouldBeSingle().values[CommonDataKinds.Event.START_DATE] shouldBe "--08-20"
    }

    @Test
    fun `build() with PartialDate without year but with hour sets START_DATE`() {
        val result = EventBuilder(Uri.EMPTY, null, Contact().apply {
            anniversary = Anniversary(PartialDate.builder()
                .date(20)
                .month(8)
                .hour(14)
                .build())
        }, true).build()

        result.shouldBeSingle().values[CommonDataKinds.Event.START_DATE] shouldBe "--08-20T14:00:00.000Z"
    }


    @Test
    fun `build() with label sets TYPE_CUSTOM and LABEL`() {
        val result = EventBuilder(Uri.EMPTY, null, Contact().apply {
            customDates += LabeledProperty(XAbDate(PartialDate.builder()
                .date(20)
                .month(8)
                .build()), "Custom Event")
        }, false).build()

        result[0].values shouldContainAll mapOf(
            CommonDataKinds.Event.TYPE to CommonDataKinds.Event.TYPE_CUSTOM,
            CommonDataKinds.Event.LABEL to "Custom Event"
        )
    }


    @Test
    fun `build() sets MIMETYPE`() {
        val c = Contact().apply {
            anniversary = Anniversary(
                LocalDate.of(1984, /* zero-based */ 7, 20)
            )
        }

        val result = EventBuilder(Uri.EMPTY, null, c, false).build()

        result[0].values[CommonDataKinds.Event.MIMETYPE] shouldBe CommonDataKinds.Event.CONTENT_ITEM_TYPE
    }


    @Test
    fun `build() with anniversary sets TYPE_ANNIVERSARY`() {
        val result = EventBuilder(Uri.EMPTY, null, Contact().apply {
            anniversary = Anniversary(
                LocalDate.of(1984, /* zero-based */ 7, 20)
            )
        }, false).build()

        result[0].values[CommonDataKinds.Event.TYPE] shouldBe CommonDataKinds.Event.TYPE_ANNIVERSARY
    }

    @Test
    fun `build() with birthday sets TYPE_BIRTHDAY`() {
        val result = EventBuilder(Uri.EMPTY, null, Contact().apply {
            birthDay = Birthday(
                LocalDate.of(1984, /* zero-based */ 7, 20)
            )
        }, false).build()

        result[0].values[CommonDataKinds.Event.TYPE] shouldBe CommonDataKinds.Event.TYPE_BIRTHDAY
    }

    @Test
    fun `build() with custom date without label sets TYPE_OTHER`() {
        val result = EventBuilder(Uri.EMPTY, null, Contact().apply {
            customDates += LabeledProperty(XAbDate(PartialDate.builder()
                .date(20)
                .month(8)
                .build()))
        }, false).build()

        result[0].values[CommonDataKinds.Event.TYPE] shouldBe CommonDataKinds.Event.TYPE_OTHER
    }

}