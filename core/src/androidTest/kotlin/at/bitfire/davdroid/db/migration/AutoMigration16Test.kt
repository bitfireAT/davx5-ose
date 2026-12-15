/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.db.migration

import androidx.sqlite.SQLiteConnection
import at.bitfire.davdroid.db.Collection.Companion.TYPE_CALENDAR
import at.bitfire.davdroid.db.Service
import at.bitfire.davdroid.db.execSQL
import dagger.hilt.android.testing.HiltAndroidTest
import io.kotest.matchers.shouldBe
import org.junit.Test

@HiltAndroidTest
class AutoMigration16Test: DatabaseMigrationTest(toVersion = 16) {

    @Test
    fun testMigrate_WithTimeZone() {
        val minimalVTimezone = """
            BEGIN:VCALENDAR
            VERSION:2.0
            PRODID:DAVx5
            BEGIN:VTIMEZONE
            TZID:America/New_York
            BEGIN:STANDARD
            TZOFFSETFROM:-0600
            TZOFFSETTO:-0600
            DTSTART:19700101T000000
            END:STANDARD
            END:VTIMEZONE
            END:VCALENDAR
        """.trimIndent()

        testMigration(
            prepare = { connection ->
                connection.execSQL("INSERT INTO service (id, accountName, type) VALUES (?, ?, ?)", 1, "test", Service.TYPE_CALDAV)
                connection.insertCollection(id = 1, timezone = minimalVTimezone)
            },
            validate = { connection ->
                connection.queryTimeZoneId(collectionId = 1) shouldBe "America/New_York"
            }
        )
    }

    @Test
    fun testMigrate_WithTimeZone_Unparseable() {
        testMigration(
            prepare = { connection ->
                connection.execSQL("INSERT INTO service (id, accountName, type) VALUES (?, ?, ?)", 1, "test", Service.TYPE_CALDAV)
                connection.insertCollection(id = 1, timezone = "Some Garbage Content")
            },
            validate = { connection ->
                connection.queryTimeZoneId(collectionId = 1) shouldBe null
            }
        )
    }

    @Test
    fun testMigrate_WithoutTimezone() {
        testMigration(
            prepare = { connection ->
                connection.execSQL("INSERT INTO service (id, accountName, type) VALUES (?, ?, ?)", 1, "test", Service.TYPE_CALDAV)
                connection.insertCollection(id = 1, timezone = null)
            },
            validate = { connection ->
                connection.queryTimeZoneId(collectionId = 1) shouldBe null
            }
        )
    }


    private fun SQLiteConnection.insertCollection(id: Long, timezone: String?) {
        execSQL(
            "INSERT INTO collection (id, serviceId, type, url, privWriteContent, privUnbind, forceReadOnly, sync, timezone) " +
                    "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)",
            id, 1, TYPE_CALENDAR, "https://example.com", true, true, false, false, timezone
        )
    }

    private fun SQLiteConnection.queryTimeZoneId(collectionId: Long): String? =
        prepare("SELECT timezoneId FROM collection WHERE id=?").use { stmt ->
            stmt.bindLong(1, collectionId)
            stmt.step() shouldBe true
            if (stmt.isNull(0)) null else stmt.getText(0)
        }

}
