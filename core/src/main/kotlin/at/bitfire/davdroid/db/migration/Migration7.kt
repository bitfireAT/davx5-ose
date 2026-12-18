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

val Migration7 = object: Migration(6, 7) {
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL("ALTER TABLE homeset ADD COLUMN privBind INTEGER NOT NULL DEFAULT 1")
        connection.execSQL("ALTER TABLE homeset ADD COLUMN displayName TEXT DEFAULT NULL")
    }
}

@Module
@InstallIn(SingletonComponent::class)
internal object Migration7Module {
    @Provides @IntoSet
    fun provide(): Migration = Migration7
}
