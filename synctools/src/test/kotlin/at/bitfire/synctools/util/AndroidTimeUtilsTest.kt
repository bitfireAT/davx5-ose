/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.util

import at.bitfire.DefaultTimezoneRule
import at.bitfire.dateTimeValue
import at.bitfire.dateValue
import at.bitfire.synctools.icalendar.requireDtStart
import at.bitfire.synctools.util.AndroidTimeUtils.androidTimezoneId
import at.bitfire.synctools.util.AndroidTimeUtils.toTimestamp
import io.kotest.assertions.assertSoftly
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.assertions.throwables.shouldThrowWithMessage
import io.kotest.matchers.collections.shouldBeSingle
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.optional.shouldBeEmpty
import io.kotest.matchers.optional.shouldBePresent
import io.kotest.matchers.shouldBe
import net.fortuna.ical4j.data.CalendarBuilder
import net.fortuna.ical4j.model.Component
import net.fortuna.ical4j.model.DateList
import net.fortuna.ical4j.model.Parameter
import net.fortuna.ical4j.model.TimeZone
import net.fortuna.ical4j.model.TimeZoneRegistryFactory
import net.fortuna.ical4j.model.component.VEvent
import net.fortuna.ical4j.model.parameter.TzId
import net.fortuna.ical4j.model.parameter.Value
import net.fortuna.ical4j.model.property.DateListProperty
import net.fortuna.ical4j.model.property.ExDate
import net.fortuna.ical4j.model.property.RDate
import org.junit.Rule
import org.junit.Test
import java.io.StringReader
import java.time.DateTimeException
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.time.chrono.JapaneseDate
import java.time.temporal.Temporal
import java.time.temporal.UnsupportedTemporalTypeException
import java.time.zone.ZoneRulesException

class AndroidTimeUtilsTest {

    @get:Rule
    val tzRule = DefaultTimezoneRule("Europe/Vienna")
    
    val tzRegistry = TimeZoneRegistryFactory.getInstance().createRegistry()!!
    val tzBerlin: TimeZone = tzRegistry.getTimeZone("Europe/Berlin")!!
    val tzToronto: TimeZone = tzRegistry.getTimeZone("America/Toronto")!!

    val exDateGenerator: ((DateList<*>) -> ExDate<*>) = { dateList ->
        ExDate(dateList)
    }


    // androidStringToRecurrenceSets

    @Test
    fun `androidStringToRecurrenceSet() with UTC times`() {
        // list of UTC times
        val exDate = AndroidTimeUtils.androidStringToRecurrenceSet(
            "20150101T103010Z,20150702T103020Z",
            allDay = false,
            generator = exDateGenerator,
        )!!

        assertSoftly(exDate) {
            getParameter<TzId>(Parameter.TZID).shouldBeEmpty()
            dates shouldHaveSize 2
            dates[0] shouldBe Instant.parse("2015-01-01T10:30:10Z")
            dates[1] shouldBe Instant.parse("2015-07-02T10:30:20Z")
        }
    }

    @Test
    fun `androidStringToRecurrenceSet() with zoned times`() {
        // list of time zone times
        val tzid = tzToronto.id

        val exDate = AndroidTimeUtils.androidStringToRecurrenceSet(
            "$tzid;20150103T113030,20150704T113040",
            allDay = false,
            generator = exDateGenerator,
        )!!

        assertSoftly(exDate) {
            getParameter<TzId>(Parameter.TZID).shouldBePresent().value shouldBe tzid
            dates shouldHaveSize 2
            dates[0] shouldBe dateTimeValue("20150103T113030", tzToronto)
            dates[1] shouldBe dateTimeValue("20150704T113040", tzToronto)
        }
    }

    @Test
    fun `androidStringToRecurrenceSet() with explicit UTC time zone`() {
        val dbStr = "UTC;20150103T113030,20150704T113040"

        val exDate = AndroidTimeUtils.androidStringToRecurrenceSet(
            dbStr,
            allDay = false,
            generator = exDateGenerator,
        )!!

        assertSoftly(exDate) {
            getParameter<TzId>(Parameter.TZID).shouldBeEmpty()
            dates shouldHaveSize 2
            dates[0] shouldBe dateTimeValue("20150103T113030Z")
            dates[1] shouldBe dateTimeValue("20150704T113040Z")
        }
    }

    @Test
    fun `androidStringToRecurrenceSet() with all-day returns dates`() {
        // list of dates
        val exDate = AndroidTimeUtils.androidStringToRecurrenceSet(
            "20150101T103010Z,20150702T103020Z",
            allDay = true,
            generator = exDateGenerator,
        )!!

        assertSoftly(exDate) {
            getParameter<TzId>(Parameter.TZID).shouldBeEmpty()
            getParameter<Value>(Parameter.VALUE).shouldBePresent() shouldBe Value.DATE
            dates shouldHaveSize 2
            dates[0] shouldBe dateValue("20150101")
            dates[1] shouldBe dateValue("20150702")
        }
    }

    @Test
    fun `androidStringToRecurrenceSet() with exclude removes matching date`() {
        val exDate = AndroidTimeUtils.androidStringToRecurrenceSet(
            "${tzToronto.id};20150103T113030,20150105T113030",
            allDay = false,
            exclude = dateTimeValue("20150103T113030", tzToronto).toInstant(),
            generator = exDateGenerator,
        )!!

        exDate.dates.shouldBeSingle() shouldBe dateTimeValue("20150105T113030", tzToronto)
    }

    @Test
    fun `androidStringToRecurrenceSet() with floating time throws IllegalStateException`() {
        shouldThrowWithMessage<IllegalStateException>("Floating DATE-TIME is not supported: 20150103T113030") {
            AndroidTimeUtils.androidStringToRecurrenceSet(
                "20150103T113030",
                allDay = false,
                generator = exDateGenerator
            )
        }
    }

    @Test
    fun `androidStringToRecurrenceSet() with invalid offset throws DateTimeException`() {
        shouldThrow<DateTimeException> {
            AndroidTimeUtils.androidStringToRecurrenceSet(
                "+25;20150103T113030",
                allDay = false,
                generator = exDateGenerator
            )
        }
    }

    @Test
    fun `androidStringToRecurrenceSet() with unknown time zone throws ZoneRulesException`() {
        shouldThrow<ZoneRulesException> {
            AndroidTimeUtils.androidStringToRecurrenceSet(
                "Europe/ABC;20150103T113030",
                allDay = false,
                generator = exDateGenerator
            )
        }
    }

    @Test
    fun `androidStringToRecurrenceSet() with empty input returns null`() {
        val exDate = AndroidTimeUtils.androidStringToRecurrenceSet(
            "",
            allDay = false,
            generator = { error("Should not be called") },
        )

        exDate.shouldBeNull()
    }

    @Test
    fun `androidStringToRecurrenceSet() with only excluded date returns null`() {
        val exDate = AndroidTimeUtils.androidStringToRecurrenceSet(
            "${tzToronto.id};20150103T113030",
            allDay = false,
            exclude = dateTimeValue("20150103T113030", tzToronto).toInstant(),
            generator = exDateGenerator,
        )

        exDate.shouldBeNull()
    }


    // recurrenceSetsToOpenTasksString

    @Test
    fun `recurrenceSetsToOpenTasksString() with UTC times`() {
        val list = ArrayList<DateListProperty<Temporal>>(1)
        list.add(RDate(DateList(
            ZonedDateTime.of(2015, 1, 1, 6, 0, 0, 0, ZoneOffset.UTC),
            ZonedDateTime.of(2015, 7, 2, 6, 0, 0, 0, ZoneOffset.UTC)
        )))

        AndroidTimeUtils.recurrenceSetsToOpenTasksString(list, tzBerlin) shouldBe "20150101T060000Z,20150702T060000Z"
    }

    @Test
    fun `recurrenceSetsToOpenTasksString() with zoned times`() {
        val list = ArrayList<DateListProperty<Temporal>>(1)
        list.add(RDate(DateList(
            ZonedDateTime.of(2015, 1, 1, 6, 0, 0, 0, tzToronto.toZoneId()),
            ZonedDateTime.of(2015, 7, 2, 6, 0, 0, 0, tzToronto.toZoneId())
        )))

        AndroidTimeUtils.recurrenceSetsToOpenTasksString(list, tzBerlin) shouldBe "20150101T120000,20150702T120000"
    }

    @Test
    fun `recurrenceSetsToOpenTasksString() with different times of day`() {
        val list = ArrayList<DateListProperty<Temporal>>(1)
        list.add(RDate(DateList(
            ZonedDateTime.of(2015, 1, 1, 1, 0, 0, 0, tzToronto.toZoneId()),
            ZonedDateTime.of(2015, 7, 2, 6, 0, 0, 0, tzToronto.toZoneId())
        )))

        AndroidTimeUtils.recurrenceSetsToOpenTasksString(list, tzBerlin) shouldBe "20150101T070000,20150702T120000"
    }

    @Test
    fun `recurrenceSetsToOpenTasksString() with times although all-day`() {
        val list = ArrayList<DateListProperty<Temporal>>(1)
        list.add(RDate(DateList(
            ZonedDateTime.of(2015, 1, 1, 6, 0, 0, 0, tzToronto.toZoneId()),
            ZonedDateTime.of(2015, 7, 2, 6, 0, 0, 0, tzToronto.toZoneId())
        )))

        AndroidTimeUtils.recurrenceSetsToOpenTasksString(list, null) shouldBe "20150101,20150702"
    }

    @Test
    fun `recurrenceSetsToOpenTasksString() with dates`() {
        val list = ArrayList<DateListProperty<Temporal>>(1)
        list.add(RDate(DateList(LocalDate.of(2015, 1, 1), LocalDate.of(2015, 7, 2))))

        AndroidTimeUtils.recurrenceSetsToOpenTasksString(list, null) shouldBe "20150101,20150702"
    }

    @Test
    fun `recurrenceSetsToOpenTasksString() with dates although time zone`() {
        val list = ArrayList<DateListProperty<Temporal>>(1)
        list.add(RDate(DateList(LocalDate.of(2015, 1, 1), LocalDate.of(2015, 7, 2))))

        AndroidTimeUtils.recurrenceSetsToOpenTasksString(list, tzBerlin) shouldBe "20150101T000000,20150702T000000"
    }


    @Test
    fun `parseDuration() with various formats`() {
        AndroidTimeUtils.parseDuration("3600S") shouldBe Duration.parse("PT3600S")
        AndroidTimeUtils.parseDuration("P3600S") shouldBe Duration.parse("PT3600S")
        AndroidTimeUtils.parseDuration("+P3600S") shouldBe Duration.parse("+PT3600S")
        AndroidTimeUtils.parseDuration("PT3600S") shouldBe Duration.parse("PT3600S")
        AndroidTimeUtils.parseDuration("+PT3600S") shouldBe Duration.parse("+PT3600S")
        AndroidTimeUtils.parseDuration("P1W3D") shouldBe java.time.Period.parse("P10D")
        AndroidTimeUtils.parseDuration("1DT") shouldBe java.time.Period.parse("P1D")
        AndroidTimeUtils.parseDuration("P2W3600S") shouldBe Duration.parse("P14DT3600S")
        AndroidTimeUtils.parseDuration("-P3D4H5M6S") shouldBe Duration.parse("-P3DT4H5M6S")
        AndroidTimeUtils.parseDuration("P1S2M3H") shouldBe Duration.parse("PT3H2M1S")
        AndroidTimeUtils.parseDuration("P1S2M3H4D") shouldBe Duration.parse("P4DT3H2M1S")
        AndroidTimeUtils.parseDuration("P1S2M3H4D1W") shouldBe Duration.parse("P11DT3H2M1S")
        AndroidTimeUtils.parseDuration("1H10S") shouldBe Duration.parse("PT1H0M10S")
    }


    @Test
    fun `toTimestamp on LocalDate should use start of UTC day`() {
        val date = LocalDate.of(2026, 3, 12)

        val timestamp = date.toTimestamp()

        timestamp shouldBe 1773273600000L
    }

    @Test
    fun `toTimestamp on LocalDateTime should use system default time zone`() {
        val date = LocalDateTime.of(2026, 3, 12, 12, 34, 56)

        val timestamp = date.toTimestamp()

        timestamp shouldBe 1773315296000L
    }

    @Test
    fun `toTimestamp on OffsetDateTime`() {
        val date = OffsetDateTime.of(2026, 3, 12, 12, 0, 0, 0, ZoneOffset.ofHours(3))

        val timestamp = date.toTimestamp()

        timestamp shouldBe 1773306000000L
    }

    @Test
    fun `toTimestamp on ZonedDateTime`() {
        val date = ZonedDateTime.of(2026, 3, 12, 12, 0, 0, 0, ZoneId.of("Europe/Helsinki"))

        val timestamp = date.toTimestamp()

        timestamp shouldBe 1773309600000L
    }

    @Test
    fun `toTimestamp on Instant`() {
        val inputTimestamp = 1773273600000L
        val date = Instant.ofEpochMilli(inputTimestamp)

        val timestamp = date.toTimestamp()

        timestamp shouldBe inputTimestamp
    }

    @Test
    fun `toTimestamp on unsupported type`() {
        shouldThrowWithMessage<UnsupportedTemporalTypeException>("Can't convert java.time.chrono.JapaneseDate to Instant") {
            JapaneseDate.now().toTimestamp()
        }
    }


    @Test
    fun `androidTimezoneId on LocalDate`() {
        val date = LocalDate.now()

        val timezoneId = date.androidTimezoneId()

        timezoneId shouldBe "UTC"
    }

    @Test
    fun `androidTimezoneId on LocalDateTime`() {
        val date = LocalDateTime.now()

        val timezoneId = date.androidTimezoneId()

        timezoneId shouldBe tzRule.defaultZoneId.id
    }

    @Test
    fun `androidTimezoneId on ZonedDateTime`() {
        val date = LocalDateTime.now().atZone(ZoneId.of("Europe/Dublin"))

        val timezoneId = date.androidTimezoneId()

        timezoneId shouldBe "Europe/Dublin"
    }

    @Test
    fun `androidTimezoneId on Instant`() {
        val date = Instant.now()

        val timezoneId = date.androidTimezoneId()

        timezoneId shouldBe "UTC"
    }

    @Test
    fun `androidTimezoneId on OffsetDateTime`() {
        shouldThrowWithMessage<IllegalArgumentException>("date-time which is neither floating nor UTC must be a ZonedDateTime") {
            OffsetDateTime.now().androidTimezoneId()
        }
    }

    @Test
    fun `androidTimezoneId on ZonedDateTime from ical4j`() {
        val cal = CalendarBuilder().build(StringReader(
            """
            BEGIN:VCALENDAR
            VERSION:2.0
            BEGIN:VTIMEZONE
            TZID:Etc/ABC
            BEGIN:STANDARD
            TZNAME:-03
            TZOFFSETFROM:-0300
            TZOFFSETTO:-0300
            DTSTART:19700101T000000
            END:STANDARD
            END:VTIMEZONE
            BEGIN:VEVENT
            SUMMARY:Test Timezones
            DTSTART;TZID=Etc/ABC:20250828T130000
            END:VEVENT
            END:VCALENDAR
            """.trimIndent()
        ))
        val vEvent = cal.getComponent<VEvent>(Component.VEVENT).get()
        val date = vEvent.requireDtStart<Temporal>().date

        shouldThrowWithMessage<IllegalArgumentException>(
            "ical4j ZoneIds are not supported. Call DatePropertyTzMapper.normalizedDate() " +
                    "before passing a date to this function."
        ) {
            date.androidTimezoneId()
        }
    }

}