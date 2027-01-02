/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.icalendar

import net.fortuna.ical4j.model.TimeZoneRegistryFactory
import org.junit.Test
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale
import java.util.logging.Logger

class AndroidTimeZonesTest {

    companion object {
        private const val ICAL4J_INTERNAL_ZONE_PREFIX = "ical4j-local-"
    }

    private val logger
        get() = Logger.getLogger(javaClass.name)

    @Test
    fun testAndroidTimeZonesAvailableInIcal4j() {
        val tzRegistry = TimeZoneRegistryFactory.getInstance().createRegistry()
        for (id in ZoneId.getAvailableZoneIds()) {
            // ical4j registers a pool of internal zone IDs with java.time. They have no rules until
            // ical4j allocates them to a registry (ical4j ≥ 4.5.1 throws a ZoneRulesException then).
            if (id.startsWith(ICAL4J_INTERNAL_ZONE_PREFIX))
                continue

            val name = ZoneId.of(id).getDisplayName(TextStyle.FULL, Locale.US)
            val info = tzRegistry.getTimeZone(id)
            if (info == null)
                logger.warning("Android timezone $id ($name) is not available in the ical4j " +
                        "timezone database. When a local event is created with $id, it won't have a " +
                        "VTIMEZONE when uploaded.")
        }
    }

}