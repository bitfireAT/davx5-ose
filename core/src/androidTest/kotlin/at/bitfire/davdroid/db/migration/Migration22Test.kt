/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.db.migration

import androidx.sqlite.SQLiteConnection
import at.bitfire.davdroid.db.execSQL
import dagger.hilt.android.testing.HiltAndroidTest
import io.kotest.matchers.shouldBe
import org.junit.Test

@HiltAndroidTest
class Migration22Test : DatabaseMigrationTest(toVersion = 22) {

    @Test
    fun testMigration_EmptyAccountTable() = testMigration(
        prepare = { /* no accounts */ },
        validate = { conn ->
            conn.count("account") shouldBe 0
        }
    )

    @Test
    fun testMigration_ExistingAccountsAreDeleted() = testMigration(
        prepare = { conn ->
            conn.execSQL("INSERT INTO account (id, name) VALUES (1, 'test')")
            conn.execSQL("INSERT INTO account_setting (accountId, `key`, value) VALUES (1, 'k', 'v')")
        },
        validate = { conn ->
            conn.count("account") shouldBe 0
            conn.count("account_setting") shouldBe 0
        }
    )


    private fun SQLiteConnection.count(table: String): Long =
        prepare("SELECT COUNT(*) FROM `$table`").use { stmt ->
            stmt.step()
            stmt.getLong(0)
        }

}
