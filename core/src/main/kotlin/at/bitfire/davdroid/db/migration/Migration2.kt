/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.db.migration

import androidx.room.migration.Migration
import androidx.sqlite.SQLiteConnection
import at.bitfire.davdroid.db.execSQL
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet

val Migration2 = object: Migration(1, 2) {
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL("ALTER TABLE collections ADD COLUMN type TEXT NOT NULL DEFAULT ''")
        connection.execSQL("ALTER TABLE collections ADD COLUMN source TEXT DEFAULT NULL")
        connection.execSQL("UPDATE collections SET type=(" +
                "SELECT CASE service WHEN ? THEN ? ELSE ? END " +
                "FROM services WHERE _id=collections.serviceID" +
                ")",
            "caldav", "CALENDAR", "ADDRESS_BOOK")
    }
}

@Module
@InstallIn(SingletonComponent::class)
internal object Migration2Module {
    @Provides @IntoSet
    fun provide(): Migration = Migration2
}
