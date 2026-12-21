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
        with(connection) {
            // There shouldn't be any existing DB accounts when this migration runs. But if there are, they will be  deleted
            // (the Android accounts will remain).
            execSQL("DELETE FROM `account`")

            // Note: Foreign key constraints are disabled during migrations. So we have to manually delete associated data :(
            execSQL("DELETE FROM `account_setting`")
            execSQL("DELETE FROM `syncstats` WHERE `collectionId` IN (SELECT `id` FROM `collection` WHERE `serviceId` IN (SELECT `id` FROM `service` WHERE `accountId` IS NOT NULL))")
            execSQL("DELETE FROM `collection` WHERE `serviceId` IN (SELECT `id` FROM `service` WHERE `accountId` IS NOT NULL)")
            execSQL("DELETE FROM `homeset` WHERE `serviceId` IN (SELECT `id` FROM `service` WHERE `accountId` IS NOT NULL)")
            execSQL("DELETE FROM `principal` WHERE `serviceId` IN (SELECT `id` FROM `service` WHERE `accountId` IS NOT NULL)")
            execSQL("DELETE FROM `service` WHERE `accountId` IS NOT NULL")

            // Can't use ALTER TABLE ... ADD COLUMN ... NOT NULL (without default): older SQLite versions (e.g. on Android 10)
            // reject it even when the table is empty. The table is empty now, so we can simply recreate it (this also
            // drops its indices).
            execSQL("DROP TABLE `account`")
            execSQL("CREATE TABLE IF NOT EXISTS `account` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `systemAccountId` TEXT NOT NULL)")
            execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_account_name` ON `account` (`name`)")
            execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_account_systemAccountId` ON `account` (`systemAccountId`)")
        }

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
