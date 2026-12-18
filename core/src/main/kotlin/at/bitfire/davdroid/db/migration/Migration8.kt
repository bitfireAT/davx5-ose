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

val Migration8 = object: Migration(7, 8) {
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL("ALTER TABLE homeset ADD COLUMN personal INTEGER NOT NULL DEFAULT 1")
        connection.execSQL("ALTER TABLE collection ADD COLUMN homeSetId INTEGER DEFAULT NULL REFERENCES homeset(id) ON DELETE SET NULL")
        connection.execSQL("ALTER TABLE collection ADD COLUMN owner TEXT DEFAULT NULL")
        connection.execSQL("CREATE INDEX index_collection_homeSetId_type ON collection(homeSetId, type)")
    }
}

@Module
@InstallIn(SingletonComponent::class)
internal object Migration8Module {
    @Provides @IntoSet
    fun provide(): Migration = Migration8
}
