/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.db

import android.content.Context
import androidx.room.Room
import androidx.room.migration.AutoMigrationSpec
import androidx.room.migration.Migration
import androidx.room.useWriterConnection
import at.bitfire.davdroid.db.migration.DatabaseMigrationTest
import at.bitfire.davdroid.db.migration.migrationTestHelper
import at.bitfire.synctools.util.SensitiveString.Companion.toSensitiveString
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldMatch
import io.kotest.matchers.string.shouldNotContain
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

    @Inject
    lateinit var converters: Converters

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
     * Creates a database with schema version 8 (the first exported one) and then migrates it to the latest version
     * like the app does (without driver). Room validates the resulting schema when opening.
     */
    @Test
    fun testAllMigrations() = runTest {
        migrationTestHelper(context, emptyList()).createDatabase(8).close()     // no auto-migrations up to v8
        val migratedDb = Room.databaseBuilder(context, AppDatabase::class.java, DatabaseMigrationTest.DB_NAME)
            .addTypeConverter(converters)
            .addMigrations(*manualMigrations.toTypedArray())
            .apply {
                for (spec in autoMigrations)
                    addAutoMigrationSpec(spec)
            }
            .build()

        try {
            migratedDb.useWriterConnection { }      // opening runs all migrations and throws if one fails
        } finally {
            migratedDb.close()
        }
    }

    @Test
    fun testSqliteVersion() = runTest {
        // e.g. "3.22.0" or "3.46.1"
        db.sqliteVersion() shouldMatch Regex("""\d+\.\d+\.\d+(\.\d+)?""")
    }

    @Test
    fun testDump_ListsRows() = runTest {
        db.serviceDao().insertOrReplaceBlocking(Service(id = 0, accountName = "test", type = Service.TYPE_CALDAV))

        val dump = db.dumpToString()

        dump shouldContain "service\n"
        dump shouldContain "test"
    }

    @Test
    fun testDump_IgnoredTable() = runTest {
        db.serviceDao().insertOrReplaceBlocking(Service(id = 0, accountName = "test1", type = Service.TYPE_CALDAV))
        db.serviceDao().insertOrReplaceBlocking(Service(id = 0, accountName = "test2", type = Service.TYPE_CALDAV))

        val dump = db.dumpToString("service")

        dump shouldContain "service: 2 row(s), data not listed here"
    }

    @Test
    fun testDump_NullValue() = runTest {
        db.serviceDao().insertOrReplaceBlocking(Service(id = 0, accountName = "test", type = Service.TYPE_CALDAV, principal = null))

        val dump = db.dumpToString()

        // NULL columns are rendered by TextTable as "—"
        dump shouldContain "—"
    }

    @Test
    fun testDump_RedactsSensitiveColumns() = runTest {
        val accountId = db.dbAccountDao().insert(DbAccount(name = "test", systemAccountId = "test-id"))
        db.accountSettingDao().insert(
            AccountSetting(accountId = accountId, key = "password", sensitiveValue = "top-secret".toSensitiveString())
        )

        val dump = db.dumpToString()

        dump shouldContain "password"
        dump shouldContain "██"
        dump shouldNotContain "top-secret"
    }


    private suspend fun AppDatabase.dumpToString(vararg ignoreTables: String): String =
        StringWriter().use {
            dump(it, arrayOf(*ignoreTables))
            return it.toString()
        }

}
