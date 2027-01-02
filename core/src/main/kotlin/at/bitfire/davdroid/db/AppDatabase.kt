/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.db

import android.accounts.AccountManager
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.deferredTransaction
import androidx.room.migration.AutoMigrationSpec
import androidx.room.migration.Migration
import androidx.room.useReaderConnection
import androidx.sqlite.SQLiteConnection
import at.bitfire.davdroid.R
import at.bitfire.davdroid.db.migration.AutoMigration12
import at.bitfire.davdroid.db.migration.AutoMigration16
import at.bitfire.davdroid.db.migration.AutoMigration18
import at.bitfire.davdroid.db.migration.AutoMigration23
import at.bitfire.davdroid.resource.local.AddressBookAccountManager
import at.bitfire.davdroid.ui.AccountsActivity
import at.bitfire.davdroid.ui.NotificationRegistry
import at.bitfire.davdroid.ui.toPendingIntent
import at.bitfire.davdroid.util.TextTable
import dagger.Lazy
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.io.Writer
import javax.inject.Singleton

/**
 * The app database. Managed via android jetpack room. Room provides an abstraction
 * layer over SQLite.
 *
 * Note: In SQLite PRAGMA foreign_keys is off by default. Room activates it for
 * production (non-test) databases.
 */
@Database(entities = [
    AccountSetting::class,
    Collection::class,
    DbAccount::class,
    HomeSet::class,
    Principal::class,
    Service::class,
    SyncStats::class,
    WebDavDocument::class,
    WebDavMount::class
], exportSchema = true, version = 23, autoMigrations = [
    AutoMigration(from = 22, to = 23, spec = AutoMigration23::class),   // webdav_mount: add credentials
    AutoMigration(from = 20, to = 21),      // service: add accountId
    AutoMigration(from = 19, to = 20),      // add account, account_setting
    AutoMigration(from = 18, to = 19),      // collection: add pushRegisteredEndpoint
    AutoMigration(from = 17, to = 18, spec = AutoMigration18::class),
    AutoMigration(from = 16, to = 17),      // collection: add VAPID key
    AutoMigration(from = 15, to = 16, spec = AutoMigration16::class),
    AutoMigration(from = 14, to = 15),
    AutoMigration(from = 13, to = 14),
    AutoMigration(from = 12, to = 13),
    AutoMigration(from = 11, to = 12, spec = AutoMigration12::class),
    AutoMigration(from = 10, to = 11),
    AutoMigration(from = 9, to = 10)
])
@TypeConverters(Converters::class)
abstract class AppDatabase: RoomDatabase() {

    @Module
    @InstallIn(SingletonComponent::class)
    object AppDatabaseModule {

        @Provides
        @Singleton
        fun appDatabase(
            accountManager: AccountManager,
            addressBookAccountManager: Lazy<AddressBookAccountManager>,
            autoMigrations: Set<@JvmSuppressWildcards AutoMigrationSpec>,
            @ApplicationContext context: Context,
            converters: Converters,
            manualMigrations: Set<@JvmSuppressWildcards Migration>,
            notificationRegistry: NotificationRegistry
        ): AppDatabase = Room
            .databaseBuilder(context, AppDatabase::class.java, "services.db")
            .addTypeConverter(converters)
            .addMigrations(*manualMigrations.toTypedArray())
            .apply {
                for (spec in autoMigrations)
                    addAutoMigrationSpec(spec)
            }
            .fallbackToDestructiveMigration(dropAllTables = true)   // as a last fallback, recreate database instead of crashing
            .addCallback(object: Callback() {
                override fun onCreate(connection: SQLiteConnection) {
                    // address book accounts that survived (e.g. app data cleared) are orphaned, and their
                    // links (DB IDs) could match new DB accounts, so remove them
                    // TODO: Handle address book accounts properly once using DB accounts is stable (#2047)
                    addressBookAccountManager.get().deleteAllLinkingDbAccount()
                }

                override fun onDestructiveMigration(connection: SQLiteConnection) {
                    notificationRegistry.notifyIfPossible(NotificationRegistry.NOTIFY_DATABASE_CORRUPTED) { requestCode ->
                        val launcherIntent = Intent(context, AccountsActivity::class.java)
                        NotificationCompat.Builder(context, notificationRegistry.CHANNEL_GENERAL)
                            .setSmallIcon(R.drawable.ic_warning_notify)
                            .setContentTitle(context.getString(R.string.database_destructive_migration_title))
                            .setContentText(context.getString(R.string.database_destructive_migration_text))
                            .setCategory(NotificationCompat.CATEGORY_ERROR)
                            .setContentIntent(launcherIntent.toPendingIntent(context, requestCode, withParentStack = false))
                            .setAutoCancel(true)
                            .build()
                    }

                    // remove all accounts because they're unfortunately useless without database
                    for (account in accountManager.getAccountsByType(context.getString(R.string.account_type)))
                        accountManager.removeAccountExplicitly(account)
                    for (account in accountManager.getAccountsByType(context.getString(R.string.account_type_db)))
                        accountManager.removeAccountExplicitly(account)
                }
            })
            .build()

    }


    // DAOs

    abstract fun accountSettingDao(): AccountSettingDao
    abstract fun collectionDao(): CollectionDao
    abstract fun dbAccountDao(): DbAccountDao
    abstract fun homeSetDao(): HomeSetDao
    abstract fun principalDao(): PrincipalDao
    abstract fun serviceDao(): ServiceDao
    abstract fun syncStatsDao(): SyncStatsDao
    abstract fun webDavDocumentDao(): WebDavDocumentDao
    abstract fun webDavMountDao(): WebDavMountDao


    // helpers

    /**
     * Version of the SQLite library that is used at runtime. On Android, this is the version
     * provided by the system (so it depends on the Android version).
     */
    suspend fun sqliteVersion(): String =
        useReaderConnection { conn ->
            conn.usePrepared("SELECT sqlite_version()") { stmt ->
                stmt.step()
                stmt.getText(0)
            }
        }

    suspend fun dump(writer: Writer, ignoreTables: Array<String>) {
        useReaderConnection { conn ->
            conn.deferredTransaction {
                // collect the table names first, so that only one statement is open at a time
                val tables = buildList {
                    usePrepared("SELECT name FROM sqlite_master WHERE type='table'") { stmt ->
                        while (stmt.step())
                            add(stmt.getText(0))
                    }
                }

                for (tableName in tables) {
                    if (ignoreTables.contains(tableName)) {
                        writer.append("$tableName: ")
                        usePrepared("SELECT COUNT(*) FROM $tableName") { stmt ->
                            if (stmt.step())
                                writer.append("${stmt.getInt(0)} row(s), data not listed here\n\n")
                        }
                    } else {
                        writer.append("$tableName\n")
                        usePrepared("SELECT * FROM $tableName") { stmt ->
                            val table = TextTable(*stmt.getColumnNames().toTypedArray())
                            val cols = stmt.getColumnCount()
                            // print rows
                            while (stmt.step()) {
                                val values = Array(cols) { idx ->
                                    val name = stmt.getColumnName(idx)
                                    // Redact columns which contain "sensitive" such as sensitiveValue in AccountSetting
                                    if (name.contains("sensitive", true)) "██"
                                    else stmt.getTextOrNull(idx)
                                }
                                table.addLine(*values)
                            }
                            writer.append(table.toString())
                        }
                    }
                }
            }
        }
    }

}