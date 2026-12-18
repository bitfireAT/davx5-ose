/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.db.migration

import android.annotation.SuppressLint
import androidx.room.migration.Migration
import androidx.room.util.foreignKeyCheck
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet

@SuppressLint("RestrictedApi")
val Migration22 = Migration(21, 22) { db ->
    // There shouldn't be any existing DB accounts when this migration runs. But if there are, they will be  deleted
    // (the Android accounts will remain).
    db.execSQL("DELETE FROM `account`")

    // Note: Foreign key constraints are disabled during migrations. So we have to manually delete associated data :(
    db.execSQL("DELETE FROM `account_setting`")
    db.execSQL("DELETE FROM `syncstats` WHERE `collectionId` IN (SELECT `id` FROM `collection` WHERE `serviceId` IN (SELECT `id` FROM `service` WHERE `accountId` IS NOT NULL))")
    db.execSQL("DELETE FROM `collection` WHERE `serviceId` IN (SELECT `id` FROM `service` WHERE `accountId` IS NOT NULL)")
    db.execSQL("DELETE FROM `homeset` WHERE `serviceId` IN (SELECT `id` FROM `service` WHERE `accountId` IS NOT NULL)")
    db.execSQL("DELETE FROM `principal` WHERE `serviceId` IN (SELECT `id` FROM `service` WHERE `accountId` IS NOT NULL)")
    db.execSQL("DELETE FROM `service` WHERE `accountId` IS NOT NULL")

    // Can't use ALTER TABLE ... ADD COLUMN ... NOT NULL (without default): SQLite < 3.3x (e.g. Android 10) rejects it
    // even when the table is empty. The table is empty now, so we can simply recreate it (this also drops its indices).
    db.execSQL("DROP TABLE `account`")
    db.execSQL("CREATE TABLE IF NOT EXISTS `account` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `systemAccountId` TEXT NOT NULL)")
    db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_account_name` ON `account` (`name`)")
    db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_account_systemAccountId` ON `account` (`systemAccountId`)")

    foreignKeyCheck(db, "account")
    foreignKeyCheck(db, "account_setting")
    foreignKeyCheck(db, "syncstats")
    foreignKeyCheck(db, "collection")
    foreignKeyCheck(db, "homeset")
    foreignKeyCheck(db, "principal")
    foreignKeyCheck(db, "service")
}

@Module
@InstallIn(SingletonComponent::class)
internal object Migration22Module {
    @Provides @IntoSet
    fun provide(): Migration = Migration22
}
