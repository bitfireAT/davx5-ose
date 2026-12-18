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

val Migration5 = object: Migration(4, 5) {
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL("ALTER TABLE collections ADD COLUMN privWriteContent INTEGER DEFAULT 0 NOT NULL")
        connection.execSQL("UPDATE collections SET privWriteContent=NOT readOnly")

        connection.execSQL("ALTER TABLE collections ADD COLUMN privUnbind INTEGER DEFAULT 0 NOT NULL")
        connection.execSQL("UPDATE collections SET privUnbind=NOT readOnly")

        // there's no DROP COLUMN in SQLite, so just keep the "readOnly" column
    }
}

@Module
@InstallIn(SingletonComponent::class)
internal object Migration5Module {
    @Provides @IntoSet
    fun provide(): Migration = Migration5
}
