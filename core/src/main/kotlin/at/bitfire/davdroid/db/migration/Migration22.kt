/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.db.migration

import android.annotation.SuppressLint
import androidx.room.migration.Migration
import androidx.room.util.foreignKeyCheck
import androidx.sqlite.SQLiteConnection
import at.bitfire.davdroid.db.execSQL
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet

@SuppressLint("RestrictedApi")
val Migration22 = object: Migration(21, 22) {
    override fun migrate(connection: SQLiteConnection) {
        // There shouldn't be any existing DB accounts when this migration runs. But if there are, they will be  deleted
        // (the Android accounts will remain).
        connection.execSQL("DELETE FROM `account`")

        // Note: Foreign key constraints are disabled during migrations. So we have to manually delete associated data :(
        connection.execSQL("DELETE FROM `account_setting`")
        connection.execSQL("DELETE FROM `syncstats` WHERE `collectionId` IN (SELECT `id` FROM `collection` WHERE `serviceId` IN (SELECT `id` FROM `service` WHERE `accountId` IS NOT NULL))")
        connection.execSQL("DELETE FROM `collection` WHERE `serviceId` IN (SELECT `id` FROM `service` WHERE `accountId` IS NOT NULL)")
        connection.execSQL("DELETE FROM `homeset` WHERE `serviceId` IN (SELECT `id` FROM `service` WHERE `accountId` IS NOT NULL)")
        connection.execSQL("DELETE FROM `principal` WHERE `serviceId` IN (SELECT `id` FROM `service` WHERE `accountId` IS NOT NULL)")
        connection.execSQL("DELETE FROM `service` WHERE `accountId` IS NOT NULL")

        connection.execSQL("ALTER TABLE `account` ADD COLUMN `systemAccountId` TEXT NOT NULL")
        connection.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_account_systemAccountId` ON `account` (`systemAccountId`)")

        foreignKeyCheck(connection, "account")
        foreignKeyCheck(connection, "account_setting")
        foreignKeyCheck(connection, "syncstats")
        foreignKeyCheck(connection, "collection")
        foreignKeyCheck(connection, "homeset")
        foreignKeyCheck(connection, "principal")
        foreignKeyCheck(connection, "service")
    }
}

@Module
@InstallIn(SingletonComponent::class)
internal object Migration22Module {
    @Provides @IntoSet
    fun provide(): Migration = Migration22
}
