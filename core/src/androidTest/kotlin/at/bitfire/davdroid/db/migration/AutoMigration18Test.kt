/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.db.migration

import androidx.sqlite.SQLiteConnection
import at.bitfire.davdroid.db.Collection.Companion.TYPE_CALENDAR
import at.bitfire.davdroid.db.execSQL
import dagger.hilt.android.testing.HiltAndroidTest
import io.kotest.matchers.shouldBe
import org.junit.Test

@HiltAndroidTest
class AutoMigration18Test : DatabaseMigrationTest(toVersion = 18) {

    @Test
    fun testMigration_AllAuthorities() {
        testMigration(
            prepare = { conn ->
                with(conn) {
                    insertService()
                    listOf(1L, 2L, 3L).forEach { id ->
                        insertCollection(id)
                    }

                    insertSyncStats(1, 1, "com.android.contacts", 1000)
                    insertSyncStats(2, 1, "com.android.calendar", 1000)
                    insertSyncStats(3, 1, "org.dmfs.tasks", 1000)
                    insertSyncStats(4, 1, "org.tasks.opentasks", 2000)
                    insertSyncStats(5, 1, "at.techbee.jtx.provider", 3000)     // highest lastSync for collection 1
                    insertSyncStats(6, 1, "unknown.authority", 1000)          // ignored

                    insertSyncStats(7, 2, "org.dmfs.tasks", 1000)
                    insertSyncStats(8, 2, "org.tasks.opentasks", 2000)        // highest lastSync for collection 2

                    insertSyncStats(9, 3, "org.tasks.opentasks", 1000)
                }
            },
            validate = { conn ->
                val found = conn.querySyncStats()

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

    private fun SQLiteConnection.insertSyncStats(id: Long, collectionId: Long, authority: String, lastSync: Long) =
        execSQL(
            "INSERT INTO syncstats (id, collectionId, authority, lastSync) VALUES (?, ?, ?, ?)",
            id, collectionId, authority, lastSync
        )

    private fun SQLiteConnection.querySyncStats(): List<Entry> {
        val entries = mutableListOf<Entry>()
        prepare("SELECT id, collectionId, dataType FROM syncstats ORDER BY id").use { stmt ->
            while (stmt.step())
                entries += Entry(stmt.getInt(0), stmt.getLong(1), stmt.getText(2))
        }
        return entries
    }


    data class Entry(
        val id: Int,
        val collectionId: Long,
        val dataType: String
    )

}
