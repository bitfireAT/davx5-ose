/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.db.migration

import androidx.room.ProvidedAutoMigrationSpec
import androidx.room.RenameColumn
import androidx.room.migration.AutoMigrationSpec
import androidx.sqlite.SQLiteConnection
import at.bitfire.davdroid.db.execSQL
import at.bitfire.synctools.icalendar.timezoneDefToTzId
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import javax.inject.Inject

/**
 * The timezone column has been renamed to timezoneId, but still contains the VTIMEZONE.
 * So we need to parse the VTIMEZONE, extract the timezone ID and save it back.
 */
@ProvidedAutoMigrationSpec
@RenameColumn(tableName = "collection", fromColumnName = "timezone", toColumnName = "timezoneId")
class AutoMigration16 @Inject constructor(): AutoMigrationSpec {

    override fun onPostMigrate(connection: SQLiteConnection) {
        // read all VTIMEZONEs before writing, because the SELECT must not still be stepped while
        // the same table is being written
        val timezoneDefs = mutableListOf<Pair<Long, String>>()   // (id, VTIMEZONE)
        connection.prepare("SELECT id, timezoneId FROM collection").use { stmt ->
            while (stmt.step()) {
                if (stmt.isNull(1)) continue
                timezoneDefs += stmt.getLong(0) to stmt.getText(1)
            }
        }

        for ((id, timezoneDef) in timezoneDefs) {
            val timezoneId = timezoneDefToTzId(timezoneDef)
            connection.execSQL("UPDATE collection SET timezoneId=? WHERE id=?", timezoneId, id)
        }
    }


    @Module
    @InstallIn(SingletonComponent::class)
    abstract class AutoMigrationModule {
        @Binds @IntoSet
        abstract fun provide(impl: AutoMigration16): AutoMigrationSpec
    }

}
