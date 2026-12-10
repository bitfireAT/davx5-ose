/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.util

import at.bitfire.dateTimeValue
import at.bitfire.dateValue
import at.bitfire.synctools.util.TimeApiExtensions.abs
import at.bitfire.synctools.util.TimeApiExtensions.isDate
import at.bitfire.synctools.util.TimeApiExtensions.isDateTime
import at.bitfire.synctools.util.TimeApiExtensions.toDuration
import at.bitfire.synctools.util.TimeApiExtensions.toLocalDate
import at.bitfire.synctools.util.TimeApiExtensions.toRfc5545Duration
import io.kotest.assertions.throwables.shouldThrowWithMessage
import io.kotest.matchers.shouldBe
import org.junit.Test
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.Period
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.time.chrono.JapaneseDate
import java.time.temporal.Temporal

class TimeApiExtensionsTest {

    @Test
    fun `isDate() on Temporal`() {
        dateValue("20200101").isDate() shouldBe true
        dateTimeValue("20200101T010203Z").isDate() shouldBe false
        (null as Temporal?).isDate() shouldBe false
    }

    @Test
    fun `isDateTime() on Temporal`() {
        dateValue("20200101").isDateTime() shouldBe false
        dateTimeValue("20200101T010203Z").isDateTime() shouldBe true
        (null as Temporal?).isDateTime() shouldBe false
    }


    @Test
    fun `abs() on negative Duration`() {
        Duration.ofMinutes(-1).abs() shouldBe Duration.ofMinutes(1)
    }

    @Test
    fun `abs() on positive Duration`() {
        Duration.ofDays(1).abs() shouldBe Duration.ofDays(1)
    }

    @Test
    fun `abs() on negative Period`() {
        Period.ofWeeks(-1).abs() shouldBe Period.ofWeeks(1)
    }

    @Test
    fun `abs() on positive Period`() {
        Period.ofDays(1).abs() shouldBe Period.ofDays(1)
    }


    @Test
    fun `toDuration() on TemporalAmount`() {
        Duration.ofHours(1).toDuration(Instant.EPOCH) shouldBe Duration.ofHours(1)
        Duration.ofDays(1).toDuration(Instant.EPOCH) shouldBe Duration.ofDays(1)
        Period.ofDays(1).toDuration(Instant.EPOCH) shouldBe Duration.ofDays(1)
        Period.ofWeeks(1).toDuration(Instant.EPOCH) shouldBe Duration.ofDays(7)
        Period.ofYears(1).toDuration(Instant.EPOCH) shouldBe Duration.ofDays(365)
        Period.ofYears(1).toDuration(Instant.ofEpochSecond(1577836800)) shouldBe Duration.ofDays(366)
    }

    @Test
    fun `toRfc5545Duration() on TemporalAmount`() {
        Duration.ofDays(0).toRfc5545Duration(Instant.EPOCH) shouldBe "PT0S"
        Duration.ofDays(14).toRfc5545Duration(Instant.EPOCH) shouldBe "P2W"
        Duration.ofDays(15).toRfc5545Duration(Instant.EPOCH) shouldBe "P15D"
        Duration.parse("P16DT1H").toRfc5545Duration(Instant.EPOCH) shouldBe "P16DT1H"
        Duration.parse("P16DT1H4M").toRfc5545Duration(Instant.EPOCH) shouldBe "P16DT1H4M"
        Duration.parse("P2DT1H4M5S").toRfc5545Duration(Instant.EPOCH) shouldBe "P2DT1H4M5S"
        Duration.parse("PT80S").toRfc5545Duration(Instant.EPOCH) shouldBe "PT1M20S"

        Period.ofWeeks(0).toRfc5545Duration(Instant.EPOCH) shouldBe "P0D"

        val date20200601 = Instant.ofEpochSecond(1590969600L)
        // 2020/06/01 + 1 year   = 2021/06/01 (365 days)
        // 2021/06/01 + 2 months = 2020/08/01 (30 days + 31 days = 61 days)
        // 2020/08/01 + 3 days   = 2020/08/04 (3 days)
        // total: 365 days + 61 days + 3 days = 429 days
        Period.of(1, 2, 3).toRfc5545Duration(date20200601) shouldBe "P429D"
        Period.ofWeeks(2).toRfc5545Duration(date20200601) shouldBe "P2W"
        Period.ofDays(14).toRfc5545Duration(date20200601) shouldBe "P2W"
        Period.ofDays(15).toRfc5545Duration(date20200601) shouldBe "P15D"
        Period.ofMonths(1).toRfc5545Duration(date20200601) shouldBe "P30D"
    }


    @Test
    fun `LocalDate_toLocalDate()`() {
        val localDate = LocalDate.now()

        val result = localDate.toLocalDate()

        result shouldBe localDate
    }

    @Test
    fun `LocalDateTime_toLocalDate()`() {
        val localDateTime = LocalDateTime.of(2026, 3, 17, 0, 0, 0)

        val result = localDateTime.toLocalDate()

        result shouldBe LocalDate.of(2026, 3, 17)
    }

    @Test
    fun `OffsetDateTime_toLocalDate()`() {
        val offsetDateTime = OffsetDateTime.of(2026, 3, 17, 0, 0, 0, 0, ZoneOffset.UTC)

        val result = offsetDateTime.toLocalDate()

        result shouldBe LocalDate.of(2026, 3, 17)
    }

    @Test
    fun `ZonedDateTime_toLocalDate()`() {
        val zonedDateTime = ZonedDateTime.of(2026, 3, 17, 0, 0, 0, 0, ZoneOffset.UTC)

        val result = zonedDateTime.toLocalDate()

        result shouldBe LocalDate.of(2026, 3, 17)
    }

    @Test
    fun `Instant_toLocalDate()`() {
        val instant = Instant.ofEpochSecond(1773754730)

        val result = instant.toLocalDate()

        result shouldBe LocalDate.of(2026, 3, 17)
    }

    @Test
    fun `toLocalDate() on unsupported type`() {
        shouldThrowWithMessage<IllegalStateException>("Unsupported Temporal type: java.time.chrono.JapaneseDate") {
            JapaneseDate.now().toLocalDate()
        }
    }

}
