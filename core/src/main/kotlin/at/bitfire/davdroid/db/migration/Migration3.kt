/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.db.migration

import androidx.room.migration.Migration
import androidx.sqlite.SQLiteConnection
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import java.util.logging.Logger

val Migration3 = object: Migration(2, 3) {
    override fun migrate(connection: SQLiteConnection) {
        // We don't have access to the context in a Room migration now, so
        // we will just drop those settings from old DAVx5 versions.
        Logger.getGlobal().warning("Dropping settings distrustSystemCerts and overrideProxy*")
    }
}

@Module
@InstallIn(SingletonComponent::class)
internal object Migration3Module {
    @Provides @IntoSet
    fun provide(): Migration = Migration3
}
