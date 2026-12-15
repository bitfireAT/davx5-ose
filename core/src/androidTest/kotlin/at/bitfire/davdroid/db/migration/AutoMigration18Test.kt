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
class AutoMigration18Test : DatabaseMigrationTest(toVersion = 18) {

    @Test
    fun testMigration_AllAuthorities() {
        testMigration(
            prepare = { connection ->
                connection.execSQL("INSERT INTO service (id, accountName, type) VALUES (?, ?, ?)", 1, "test", Service.TYPE_CALDAV)
                listOf(1L, 2L, 3L).forEach { id ->
                    connection.insertCollection(id)
                }

                listOf(
                    SyncStatsRow(1, 1, "com.android.contacts", 1000),
                    SyncStatsRow(2, 1, "com.android.calendar", 1000),
                    SyncStatsRow(3, 1, "org.dmfs.tasks", 1000),
                    SyncStatsRow(4, 1, "org.tasks.opentasks", 2000),
                    SyncStatsRow(5, 1, "at.techbee.jtx.provider", 3000), // highest lastSync for collection 1
                    SyncStatsRow(6, 1, "unknown.authority", 1000),  // ignored

                    SyncStatsRow(7, 2, "org.dmfs.tasks", 1000),
                    SyncStatsRow(8, 2, "org.tasks.opentasks", 2000), // highest lastSync for collection 2

                    SyncStatsRow(9, 3, "org.tasks.opentasks", 1000),
                ).forEach { connection.insertSyncStats(it) }
            },
            validate = { connection ->
                val found = connection.querySyncStats()

                // Expect one TASKS row per collection (collections 1, 2, 3)
                found shouldBe listOf(
                    Entry(1, 1, "CONTACTS"),
                    Entry(2, 1, "EVENTS"),
                    Entry(5, 1, "TASKS"),   // highest lastSync TASK for collection 1 is JTX Board
                    Entry(8, 2, "TASKS"),   // highest lastSync TASK for collection 2
                    Entry(9, 3, "TASKS"),   // only TASK for collection 3
                )
            }
        )
    }


    private fun SQLiteConnection.insertCollection(id: Long) {
        execSQL(
            "INSERT INTO collection (id, serviceId, url, type, privWriteContent, privUnbind, forceReadOnly, sync) " +
                    "VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
            id, 1, "https://example.com/$id", TYPE_CALENDAR, true, true, false, true
        )
    }

    private fun SQLiteConnection.insertSyncStats(row: SyncStatsRow) {
        execSQL(
            "INSERT INTO syncstats (id, collectionId, authority, lastSync) VALUES (?, ?, ?, ?)",
            row.id, row.collectionId, row.authority, row.lastSync
        )
    }

    private fun SQLiteConnection.querySyncStats(): List<Entry> {
        val entries = mutableListOf<Entry>()
        prepare("SELECT id, collectionId, dataType FROM syncstats ORDER BY id").use { stmt ->
            while (stmt.step())
                entries += Entry(stmt.getInt(0), stmt.getLong(1), stmt.getText(2))
        }
        return entries
    }


    /** A `syncstats` row as it exists before the migration (column `authority` instead of `dataType`). */
    private data class SyncStatsRow(
        val id: Int,
        val collectionId: Long,
        val authority: String,
        val lastSync: Long
    )

    data class Entry(
        val id: Int,
        val collectionId: Long,
        val dataType: String
    )

}
