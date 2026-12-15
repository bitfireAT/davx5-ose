/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.db.migration

import android.content.Context
import androidx.room.migration.AutoMigrationSpec
import androidx.room.migration.Migration
import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.test.platform.app.InstrumentationRegistry
import at.bitfire.davdroid.db.AppDatabase
import at.bitfire.davdroid.db.Service
import at.bitfire.davdroid.db.execSQL
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.android.testing.HiltAndroidRule
import org.junit.Before
import org.junit.Rule
import javax.inject.Inject

/**
 * Helper for testing the database migration from [toVersion] - 1 to [toVersion].
 *
 * @param toVersion     The target version to migrate to.
 */
abstract class DatabaseMigrationTest(
    private val toVersion: Int
) {

    @Inject
    lateinit var autoMigrations: Set<@JvmSuppressWildcards AutoMigrationSpec>

    @Inject @ApplicationContext
    lateinit var context: Context

    @Inject
    lateinit var manualMigrations: Set<@JvmSuppressWildcards Migration>

    @get:Rule
    val hiltRule = HiltAndroidRule(this)


    @Before
    fun setup() {
        hiltRule.inject()
    }


    /**
     * Used for testing the migration process from [toVersion]-1 to [toVersion].
     *
     * Note: SQLite's foreign key constraint enforcement is not enabled in tests. Room enables it
     * for production database connections.
     *
     * @param prepare      Callback to prepare the database. Will be run with database schema in version [toVersion] - 1.
     * @param validate     Callback to validate the migration result. Will be run with database schema in version [toVersion].
     */
    protected fun testMigration(
        prepare: (SQLiteConnection) -> Unit,
        validate: (SQLiteConnection) -> Unit
    ) {
        val helper = migrationTestHelper(context, autoMigrations.toList())

        // createDatabase() fails when the database file already exists
        context.deleteDatabase(DB_NAME)

        // Prepare the database with the initial version.
        helper.createDatabase(toVersion - 1).use { conn ->
            prepare(conn)
        }

        // Re-open the database with the new version and provide all the migrations.
        helper.runMigrationsAndValidate(toVersion, manualMigrations.toList()).use { conn ->
            validate(conn)
        }
    }

    /** Inserts a minimal CalDAV service, which the `collection` test rows can refer to. */
    protected fun SQLiteConnection.insertService(id: Long = 1) =
        execSQL("INSERT INTO service (id, accountName, type) VALUES (?, ?, ?)", id, "test", Service.TYPE_CALDAV)


    companion object {
        const val DB_NAME = "test"
    }

}

/**
 * [MigrationTestHelper] for the app database, writing to [DatabaseMigrationTest.DB_NAME].
 *
 * Callers must delete that database file first (`context.deleteDatabase`), because `createDatabase`
 * fails when it already exists.
 */
internal fun migrationTestHelper(
    context: Context,
    autoMigrationSpecs: List<AutoMigrationSpec>
) = MigrationTestHelper(
    instrumentation = InstrumentationRegistry.getInstrumentation(),
    file = context.getDatabasePath(DatabaseMigrationTest.DB_NAME),
    driver = AndroidSQLiteDriver(),
    databaseClass = AppDatabase::class,
    autoMigrationSpecs = autoMigrationSpecs
)
