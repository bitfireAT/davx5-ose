/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.icalendar

import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.shouldBe
import net.fortuna.ical4j.data.CalendarBuilder
import net.fortuna.ical4j.model.Component
import net.fortuna.ical4j.model.TimeZoneRegistryFactory
import net.fortuna.ical4j.model.component.VTimeZone
import net.fortuna.ical4j.util.TimeZones
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZonedDateTime

class VTimeZoneMinifierTest {

    private val tzRegistry = TimeZoneRegistryFactory.getInstance().createRegistry()
    val tzUTC = tzRegistry.getTimeZone(TimeZones.UTC_ID)!!

    private val vtzUTC = tzUTC.vTimeZone

    // Austria (Europa/Vienna) uses DST regularly
    private val vtzVienna = readTimeZone("Vienna.ics")

    // Pakistan (Asia/Karachi) used DST only in 2002, 2008 and 2009; no known future occurrences
    private val vtzKarachi = readTimeZone("Karachi.ics")

    // Somalia (Africa/Mogadishu) has never used DST
    private val vtzMogadishu = readTimeZone("Mogadishu.ics")

    private val minifier = VTimeZoneMinifier()
    

    @Test
    fun `minify() keeps only observance of UTC`() {
        // Keep the only observance for UTC.
        // DATE-TIME values in UTC are usually noted with ...Z and don't have a VTIMEZONE,
        // but it is allowed to write them as TZID=Etc/UTC.
        vtzUTC.observances shouldHaveSize 1

        val minified = minifier.minify(vtzUTC, vtzUTC.zonedDateTime("2020-06-12T00:00"))

        minified.observances shouldHaveSize 1
    }

    @Test
    fun `minify() removes obsolete observances when DST is used`() {
        // Remove obsolete observances when DST is used.
        vtzVienna.observances shouldHaveSize 6
        // By default, the earliest observance is in 1893. We can drop that for events in 2020.
        vtzVienna.observances.mapNotNull { it.startDate }.minOfOrNull { it.date } shouldBe LocalDateTime.parse("1893-04-01T00:00:00")

        val minified = minifier.minify(vtzVienna, vtzVienna.zonedDateTime("2020-01-01"))

        minified.observances shouldHaveSize 2
        // now earliest observance for STANDARD/DAYLIGHT is 1996/1981
        minified.observances[0].startDate?.date shouldBe LocalDateTime.parse("1996-10-27T03:00:00")
        minified.observances[1].startDate?.date shouldBe LocalDateTime.parse("1981-03-29T02:00:00")
    }

    @Test
    fun `minify() removes obsolete observances when DST is not used`() {
        // Remove obsolete observances when DST is not used. Mogadishu had several time zone changes,
        // but now there is a simple offset without DST.
        vtzMogadishu.observances shouldHaveSize 4

        val minified = minifier.minify(vtzMogadishu, vtzMogadishu.zonedDateTime("1961-10-01"))

        minified.observances shouldHaveSize 1
    }

    @Test
    fun `minify() keeps future observances`() {
        // Keep future observances.
        minifier.minify(vtzVienna, vtzVienna.zonedDateTime("1975-10-01")).let { minified ->
            val sortedStartDates = minified.observances
                .mapNotNull { it.startDate?.date }
                .sorted()
                .map { it.toString() }

            sortedStartDates shouldBe listOf("1916-04-30T23:00", "1916-10-01T01:00", "1981-03-29T02:00", "1996-10-27T03:00")
        }

        minifier.minify(vtzKarachi, vtzKarachi.zonedDateTime("1961-10-01")).let { minified ->
            minified.observances shouldHaveSize 4
        }

        minifier.minify(vtzKarachi, vtzKarachi.zonedDateTime("1975-10-01")).let { minified ->
            minified.observances shouldHaveSize 3
        }

        minifier.minify(vtzMogadishu, vtzMogadishu.zonedDateTime("1931-10-01")).let { minified ->
            minified.observances shouldHaveSize 3
        }
    }

    @Test
    fun `minify() keeps DST when start is in DST`() {
        // Keep DST when there are no obsolete observances, but start time is in DST.
        minifier.minify(vtzKarachi, vtzKarachi.zonedDateTime("2009-10-31")).let { minified ->
            minified.observances shouldHaveSize 2
        }
    }

    @Test
    fun `minify() removes DST when not used anymore`() {
        // Remove obsolete observances (including DST) when DST is not used anymore.
        minifier.minify(vtzKarachi, vtzKarachi.zonedDateTime("2010-01-01")).let { minified ->
            minified.observances shouldHaveSize 1
        }
    }


    private fun readTimeZone(fileName: String): VTimeZone {
        javaClass.classLoader!!.getResourceAsStream("tz/$fileName").use { tzStream ->
            val cal = CalendarBuilder().build(tzStream)
            val vTimeZone = cal.getComponent<VTimeZone>(Component.VTIMEZONE).get()
            return vTimeZone
        }
    }

    private fun VTimeZone.zonedDateTime(dateTimeStr: String): ZonedDateTime {
        val dateTimeText = if ('T' in dateTimeStr) dateTimeStr else "${dateTimeStr}T00:00:00"
        val zoneId = ZoneId.of(timeZoneId?.value)
        return ZonedDateTime.of(LocalDateTime.parse(dateTimeText), zoneId)
    }

}