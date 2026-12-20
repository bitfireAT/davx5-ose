/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools

import at.bitfire.synctools.icalendar.AssociatedEvents
import at.bitfire.synctools.icalendar.CalendarUidSplitter
import at.bitfire.synctools.icalendar.ICalendarGenerator
import at.bitfire.synctools.icalendar.ICalendarParser
import at.bitfire.synctools.icalendar.requireDtStart
import at.bitfire.synctools.util.AndroidTimeUtils
import at.bitfire.synctools.util.RecurrenceUtils
import at.bitfire.synctools.vcard.VCardGenerator
import at.bitfire.synctools.vcard.VCardParser
import ezvcard.VCard
import ezvcard.VCardVersion
import io.kotest.assertions.assertSoftly
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import net.fortuna.ical4j.model.Calendar
import net.fortuna.ical4j.model.Component
import net.fortuna.ical4j.model.DateList
import net.fortuna.ical4j.model.Parameter
import net.fortuna.ical4j.model.Property
import net.fortuna.ical4j.model.Recur
import net.fortuna.ical4j.model.TimeZoneRegistryFactory
import net.fortuna.ical4j.model.component.VEvent
import net.fortuna.ical4j.model.component.VTimeZone
import net.fortuna.ical4j.model.parameter.Cn
import net.fortuna.ical4j.model.property.Attendee
import net.fortuna.ical4j.model.property.Description
import net.fortuna.ical4j.model.property.ExDate
import net.fortuna.ical4j.model.property.RDate
import net.fortuna.ical4j.model.property.Summary
import org.junit.Test
import java.io.StringReader
import java.io.StringWriter
import java.time.Instant
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.time.temporal.Temporal

/**
 * Detects some library calls that are neither available on old Android versions nor desugared.
 * Whenever there's a specific desugaring problem (like: method not desugared), add a test here.
 *
 * **This class can't find all desugaring problems.** If these tests succeed, it doesn't mean that everything
 * works well on all Android versions, however we can exclude specific problems / regressions.
 *
 * Tests in this class must not use MockK features that are not supported on Android <=P:
 * https://mockk.io/ANDROID.html
 *
 * Only useful on the lowest API level that we test.
 */
class DesugaringTest {

    /**
     * ical4j registers its own `ZoneRulesProvider`, which has to work with the desugared `java.time`.
     *
     * Also runs `ZoneId.getAvailableZoneIds()` (calling it over `ZoneOffset` was a problem, see commit dc17fcde8).
     */
    @Test
    fun testICalendar_CustomTimezone() {
        val iCalendar = """
            BEGIN:VCALENDAR
            VERSION:2.0
            PRODID:-//Test//EN
            BEGIN:VTIMEZONE
            TZID:Custom/Test
            BEGIN:STANDARD
            DTSTART:19700101T000000
            TZOFFSETFROM:+0130
            TZOFFSETTO:+0130
            END:STANDARD
            END:VTIMEZONE
            BEGIN:VEVENT
            UID:custom-timezone
            DTSTAMP:20260101T000000Z
            DTSTART;TZID=Custom/Test:20260115T100000
            END:VEVENT
            END:VCALENDAR
            """.toCrlf()

        val event = parseICalendar(iCalendar).events().main!!

        event.start() shouldBe Instant.parse("2026-01-15T08:30:00Z")
    }

    /** Regression test for https://github.com/bitfireAT/davx5-ose/issues/3083 */
    @Test
    fun testICalendar_EscapedText() {
        val iCalendar = """
            BEGIN:VCALENDAR
            VERSION:2.0
            PRODID:-//Test//EN
            BEGIN:VEVENT
            UID:escaped-text
            DTSTAMP:20260101T000000Z
            DTSTART:20260115T100000Z
            SUMMARY:a\nb\, c\\nd
            END:VEVENT
            END:VCALENDAR
            """.toCrlf()

        val event = parseICalendar(iCalendar).events().main!!

        event.getRequiredProperty<Summary>(Property.SUMMARY).value shouldBe "a\nb, c\\nd"
    }

    /** Also runs ical4j's `TzHelper`, see https://github.com/bitfireAT/synctools/issues/244 */
    @Test
    fun testICalendar_RoundTrip() {
        val iCalendar = """
            BEGIN:VCALENDAR
            VERSION:2.0
            PRODID:-//Test//EN
            BEGIN:VTIMEZONE
            TZID:Europe/Vienna
            BEGIN:STANDARD
            DTSTART:19961027T030000
            RRULE:FREQ=YEARLY;BYMONTH=10;BYDAY=-1SU
            TZOFFSETFROM:+0200
            TZOFFSETTO:+0100
            END:STANDARD
            BEGIN:DAYLIGHT
            DTSTART:19810329T020000
            RRULE:FREQ=YEARLY;BYMONTH=3;BYDAY=-1SU
            TZOFFSETFROM:+0100
            TZOFFSETTO:+0200
            END:DAYLIGHT
            END:VTIMEZONE
            BEGIN:VEVENT
            UID:round-trip
            DTSTAMP:20260101T000000Z
            DTSTART;TZID=Europe/Vienna:20260115T100000
            DTEND;TZID=Europe/Vienna:20260115T110000
            RRULE:FREQ=DAILY;COUNT=5
            DESCRIPTION:Line 1\nLine 2\, with comma
            ATTENDEE;CN="Test ^'Nick^' User":mailto:test@example.com
            BEGIN:VALARM
            ACTION:DISPLAY
            DESCRIPTION:Alarm
            TRIGGER:-PT1H
            END:VALARM
            END:VEVENT
            BEGIN:VEVENT
            UID:round-trip
            DTSTAMP:20260101T000000Z
            RECURRENCE-ID;TZID=Europe/Vienna:20260116T100000
            DTSTART;TZID=Europe/Vienna:20260116T120000
            DTEND;TZID=Europe/Vienna:20260116T130000
            END:VEVENT
            END:VCALENDAR
            """.toCrlf()

        val generated = StringWriter()
        ICalendarGenerator().write(parseICalendar(iCalendar).events(), generated)
        val result = parseICalendar(generated.toString())

        val events = result.events()
        assertSoftly(events.main.shouldNotBeNull()) {
            start() shouldBe Instant.parse("2026-01-15T09:00:00Z")
            getRequiredProperty<Property>(Property.RRULE).value shouldBe "FREQ=DAILY;COUNT=5"
            getRequiredProperty<Description>(Property.DESCRIPTION).value shouldBe "Line 1\nLine 2, with comma"
            getRequiredProperty<Attendee>(Property.ATTENDEE)
                .getRequiredParameter<Cn>(Parameter.CN).value shouldBe "Test \"Nick\" User"
            alarms.single().getRequiredProperty<Property>(Property.TRIGGER).value shouldBe "-PT1H"
        }
        events.exceptions.map { it.start() } shouldBe listOf(Instant.parse("2026-01-16T11:00:00Z"))
        result.getComponent<VTimeZone>(Component.VTIMEZONE).isPresent shouldBe true
    }

    /** Uses `LocalDate.ofInstant()`, which is only available since API level 34 and needs desugaring. */
    @Test
    fun testRecurrence_AndroidStringToRecurrenceSet_AllDay() {
        val exDates = "20260115T000000Z,20260116T000000Z"

        val result = AndroidTimeUtils.androidStringToRecurrenceSet(exDates, allDay = true) { ExDate(it) }

        result.shouldNotBeNull().dates shouldBe listOf(LocalDate.of(2026, 1, 15), LocalDate.of(2026, 1, 16))
    }

    /**
     * Repairing UNTIL used `LocalTime.ofInstant()`, which wasn't desugared.
     *
     * See https://github.com/bitfireAT/davx5/issues/125 and commit 5a889101b.
     */
    @Test
    fun testRecurrence_AlignUntil() {
        val recur = Recur<Temporal>("FREQ=DAILY;UNTIL=20260120")
        val start = ZonedDateTime.of(2026, 1, 15, 10, 0, 0, 0, ZoneId.of("Europe/Vienna"))

        val result = RecurrenceUtils.alignUntil(recur, start)

        result.until shouldBe Instant.parse("2026-01-20T09:00:00Z")
    }

    /** `TimeZone.toZoneId()` didn't work with older desugaring libraries, see commit 65add1c0a. */
    @Test
    fun testRecurrence_RecurrenceSetsToOpenTasksString() {
        val rDate = RDate(DateList(OffsetDateTime.of(2026, 1, 15, 10, 0, 0, 0, ZoneOffset.ofHours(3))))
        val vienna = TimeZoneRegistryFactory.getInstance().createRegistry().getTimeZone("Europe/Vienna")

        val result = AndroidTimeUtils.recurrenceSetsToOpenTasksString(listOf(rDate), vienna)

        result shouldBe "20260115T080000"
    }

    @Test
    fun testVCard_RoundTrip() {
        val vCard = """
            BEGIN:VCARD
            VERSION:4.0
            FN:Test User
            N:User;Test;;;
            BDAY:19900521
            NOTE:Line 1\nLine 2\, with comma
            ADR;LABEL="Street 1^nCity ^'Center^'":;;Street 1;City;;;
            END:VCARD
            """.toCrlf()

        val generated = StringWriter()
        VCardGenerator(VCardVersion.V4_0, includeTrailingSemicolons = true).write(parseVCard(vCard), generated)
        val result = parseVCard(generated.toString())

        assertSoftly(result) {
            formattedName.value shouldBe "Test User"
            structuredName.family shouldBe "User"
            birthday.date shouldBe LocalDate.of(1990, 5, 21)
            notes.single().value shouldBe "Line 1\nLine 2, with comma"
            // ez-vcard decodes ^n to the system line separator, which is \n on Android
            addresses.single().label shouldBe "Street 1\nCity \"Center\""
        }
    }


    // helpers

    private fun parseICalendar(iCalendar: String): Calendar =
        ICalendarParser().parse(StringReader(iCalendar))

    private fun parseVCard(vCard: String): VCard =
        VCardParser().parse(StringReader(vCard)).shouldNotBeNull()

    private fun Calendar.events(): AssociatedEvents =
        CalendarUidSplitter<VEvent>().associateByUid(this, Component.VEVENT).values.single()

    // Instant.from() instead of our toInstant(), because it fails when the time zone got lost (LocalDateTime)
    private fun VEvent.start(): Instant =
        Instant.from(requireDtStart<Temporal>().date)

    private fun String.toCrlf() =
        trimIndent().replace("\n", "\r\n") + "\r\n"

}
