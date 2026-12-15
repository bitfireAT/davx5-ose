/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.db.migration

import android.provider.CalendarContract
import android.provider.ContactsContract
import androidx.room.ProvidedAutoMigrationSpec
import androidx.room.RenameColumn
import androidx.room.migration.AutoMigrationSpec
import androidx.sqlite.SQLiteConnection
import at.bitfire.davdroid.db.execSQL
import at.bitfire.davdroid.sync.SyncDataType
import at.bitfire.synctools.storage.TaskProvider
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import javax.inject.Inject

/**
 * Renames syncstats.authority to dataType, and maps values to SyncDataType enum names.
 */
@ProvidedAutoMigrationSpec
@RenameColumn(tableName = "syncstats", fromColumnName = "authority", toColumnName = "dataType")
class AutoMigration18 @Inject constructor() : AutoMigrationSpec {

    override fun onPostMigrate(connection: SQLiteConnection) {
        // Drop old unique index
        connection.execSQL("DROP INDEX IF EXISTS index_syncstats_collectionId_authority")

        // read all rows before writing, because the SELECT must not still be stepped while
        // the same table is being written
        val rows = buildList {
            connection.prepare(
                "SELECT id, collectionId, dataType, lastSync FROM syncstats ORDER BY lastSync DESC"
            ).use { stmt ->
                while (stmt.step())
                    add(SyncStatsRow(
                            id = stmt.getLong(0),
                            collectionId = stmt.getLong(1),
                            authority = stmt.getText(2)
                        ))
            }
        }

        val seen = mutableSetOf<Pair<Long, String>>() // (collectionId, dataType)
        for (row in rows) {
            val dataType = when (row.authority) {
                ContactsContract.AUTHORITY -> SyncDataType.CONTACTS.name
                CalendarContract.AUTHORITY -> SyncDataType.EVENTS.name
                TaskProvider.ProviderName.JtxBoard.authority,
                TaskProvider.ProviderName.TasksOrg.authority,
                TaskProvider.ProviderName.OpenTasks.authority -> SyncDataType.TASKS.name
                else -> {
                    connection.execSQL("DELETE FROM syncstats WHERE id = ?", row.id)
                    continue
                }
            }

            val keyValue = row.collectionId to dataType
            if (seen.contains(keyValue))
                connection.execSQL("DELETE FROM syncstats WHERE id = ?", row.id)
            else {
                connection.execSQL("UPDATE syncstats SET dataType = ? WHERE id = ?", dataType, row.id)
                seen.add(keyValue)
            }
        }

        // Create new unique index
        connection.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_syncstats_collectionId_dataType ON syncstats (collectionId, dataType)")
    }


    private data class SyncStatsRow(
        val id: Long,
        val collectionId: Long,
        val authority: String
    )


    @Module
    @InstallIn(SingletonComponent::class)
    abstract class AutoMigrationModule {
        @Binds
        @IntoSet
        abstract fun provide(impl: AutoMigration18): AutoMigrationSpec
    }

}
