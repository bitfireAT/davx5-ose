/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.mapping.calendar.builder

import at.bitfire.dateTimeValue
import at.bitfire.dateValue
import at.bitfire.synctools.mapping.calendar.builder.AndroidRecurrenceMapper.androidRecurrenceDatesString
import io.kotest.matchers.shouldBe
import net.fortuna.ical4j.model.TimeZone
import net.fortuna.ical4j.model.TimeZoneRegistryFactory
import org.junit.Test

class AndroidRecurrenceMapperTest {

    val tzRegistry = TimeZoneRegistryFactory.getInstance().createRegistry()!!
    val tzBerlin: TimeZone = tzRegistry.getTimeZone("Europe/Berlin")!!
    val tzToronto: TimeZone = tzRegistry.getTimeZone("America/Toronto")!!

    @Test
    fun `androidRecurrenceDatesString() with DATEs`() {
        // DATEs (without time) have to be converted to <date>THHmmssZ for Android
        val dates = listOf(dateValue("20150101"), dateValue("20150702"))
        val startDate = dateValue("20150101")

        val result = androidRecurrenceDatesString(dates, startDate)

        result shouldBe "20150101T000000Z,20150702T000000Z"
    }

    @Test
    fun `androidRecurrenceDatesString() with DATEs although DTSTART is DATE-TIME`() {
        // DATEs (without time) have to be converted to <date>THHmmssZ for Android
        val dates = listOf(dateValue("20150101"), dateValue("20150702"))
        val startDate = dateTimeValue("20150101T043210", tzBerlin)

        val result = androidRecurrenceDatesString(dates, startDate)

        result shouldBe "20150101T033210Z,20150702T023210Z"
    }

    @Test
    fun `androidRecurrenceDatesString() with DATEs although DTSTART is DATE-TIME in month with less days`() {
        // DATEs (without time) have to be converted to <date>THHmmssZ for Android
        val dates = listOf(dateValue("20240531"))
        val startDate = dateTimeValue("20240401T114500", tzBerlin)

        val result = androidRecurrenceDatesString(dates, startDate)

        result shouldBe "20240531T094500Z"
    }

    @Test
    fun `androidRecurrenceDatesString() with DATE-TIMEs although DTSTART is all-day`() {
        // DATE-TIME (floating time or UTC) recurrences for all-day events have to be converted to <date>T000000Z for Android
        val dates = listOf(dateTimeValue("20150101T000000"), dateTimeValue("20150702T000000Z"))
        val startDate = dateValue("20150101")

        val result = androidRecurrenceDatesString(dates, startDate)

        result shouldBe "20150101T000000Z,20150702T000000Z"
    }

    @Test
    fun `androidRecurrenceDatesString() with two DATE-TIMEs in same timezone`() {
        // two separate entries, both with timezone Toronto
        val dates = listOf(
            dateTimeValue("20150103T113030", tzToronto),
            dateTimeValue("20150704T113040", tzToronto),
        )
        val startDate = dateTimeValue("20150103T113030", tzToronto)

        val result = androidRecurrenceDatesString(dates, startDate)

        result shouldBe "America/Toronto;20150103T113030,20150704T113040"
    }

    @Test
    fun `androidRecurrenceDatesString() with two DATE-TIMEs in different timezones`() {
        // two separate entries, one with timezone Toronto, one with Berlin
        // 2015/01/03 11:30:30 Toronto [-5] = 2015/01/03 16:30:30 UTC
        // DST: 2015/07/04 11:30:40 Berlin  [+2] = 2015/07/04 09:30:40 UTC = 2015/07/04 05:30:40 Toronto [-4]
        val dates = listOf(
            dateTimeValue("20150103T113030", tzToronto),
            dateTimeValue("20150704T113040", tzBerlin),
        )
        val startDate = dateTimeValue("20150103T113030", tzToronto)

        val result = androidRecurrenceDatesString(dates, startDate)

        result shouldBe "America/Toronto;20150103T113030,20150704T053040"
    }

    @Test
    fun `androidRecurrenceDatesString() with two DATE-TIMEs and UTC DTSTART`() {
        // two separate entries, one with timezone Toronto, one with Berlin
        // 2015/01/03 11:30:30 Toronto [-5] = 2015/01/03 16:30:30 UTC
        // DST: 2015/07/04 11:30:40 Berlin  [+2] = 2015/07/04 09:30:40 UTC = 2015/07/04 05:30:40 Toronto [-4]
        val dates = listOf(
            dateTimeValue("20150103T113030Z"),
            dateTimeValue("20150704T113040", tzBerlin),
        )
        val startDate = dateTimeValue("20150103T113030Z")

        val result = androidRecurrenceDatesString(dates, startDate)

        result shouldBe "20150103T113030Z,20150704T093040Z"
    }

    @Test
    fun `androidRecurrenceDatesString() with UTC DATE-TIMEs`() {
        val dates = listOf(dateTimeValue("20150101T103010Z"), dateTimeValue("20150102T103020Z"))
        val startDate = dateTimeValue("20150101T103010Z")

        val result = androidRecurrenceDatesString(dates, startDate)

        result shouldBe "20150101T103010Z,20150102T103020Z"
    }

}