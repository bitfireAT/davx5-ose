/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.db

import android.content.Context
import androidx.room.migration.AutoMigrationSpec
import androidx.room.migration.Migration
import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.test.platform.app.InstrumentationRegistry
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import io.kotest.matchers.string.shouldContain
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.io.StringWriter
import javax.inject.Inject

@HiltAndroidTest
class AppDatabaseTest {

    @get:Rule
    val hiltRule = HiltAndroidRule(this)

    @Inject
    lateinit var autoMigrations: Set<@JvmSuppressWildcards AutoMigrationSpec>

    @Inject @ApplicationContext
    lateinit var context: Context

    @Inject
    lateinit var db: AppDatabase

    @Inject
    lateinit var manualMigrations: Set<@JvmSuppressWildcards Migration>

    @Before
    fun setup() {
        hiltRule.inject()
    }


    /**
     * Creates a database with schema version 8 (the first exported one) and then migrates it to the latest version.
     */
    @Test
    fun testAllMigrations() {
        val helper = MigrationTestHelper(
            instrumentation = InstrumentationRegistry.getInstrumentation(),
            file = context.getDatabasePath(TEST_DB),
            driver = AndroidSQLiteDriver(),
            databaseClass = AppDatabase::class,
            autoMigrationSpecs = autoMigrations.toList()
        )

        // createDatabase() fails when the database file already exists
        context.deleteDatabase(TEST_DB)

        helper.createDatabase(8).close()

        helper.runMigrationsAndValidate(22, manualMigrations.toList()).close()
    }

    @Test
    fun testDump_ListsRows() = runTest {
        db.serviceDao().insertOrReplaceBlocking(Service(id = 0, accountName = "test", type = Service.TYPE_CALDAV))

        val writer = StringWriter()
        db.dump(writer, emptyArray())

        writer.toString() shouldContain "service\n"
        writer.toString() shouldContain "test"
    }

    @Test
    fun testDump_IgnoredTable() = runTest {
        db.serviceDao().insertOrReplaceBlocking(Service(id = 0, accountName = "test1", type = Service.TYPE_CALDAV))
        db.serviceDao().insertOrReplaceBlocking(Service(id = 0, accountName = "test2", type = Service.TYPE_CALDAV))

        val writer = StringWriter()
        db.dump(writer, arrayOf("service"))

        writer.toString() shouldContain "service: 2 row(s), data not listed here"
    }

    @Test
    fun testDump_NullValue() = runTest {
        db.serviceDao().insertOrReplaceBlocking(Service(id = 0, accountName = "test", type = Service.TYPE_CALDAV, principal = null))

        val writer = StringWriter()
        db.dump(writer, emptyArray())

        // NULL columns are rendered by TextTable as "—"
        writer.toString() shouldContain "—"
    }


    companion object {
        const val TEST_DB = "test"
    }

}
