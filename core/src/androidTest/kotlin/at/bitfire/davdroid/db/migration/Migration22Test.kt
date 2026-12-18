/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.db.migration

import dagger.hilt.android.testing.HiltAndroidTest
import io.kotest.matchers.shouldBe
import org.junit.Test

@HiltAndroidTest
class Migration22Test : DatabaseMigrationTest(toVersion = 22) {

    @Test
    fun testMigration_EmptyAccountTable() = testMigration(
        prepare = { /* no accounts */ },
        validate = { db ->
            db.query("SELECT COUNT(*) FROM account").use { c ->
                c.moveToFirst()
                c.getInt(0) shouldBe 0
            }
        }
    )

    @Test
    fun testMigration_ExistingAccountsAreDeleted() = testMigration(
        prepare = { db ->
            db.execSQL("INSERT INTO account (id, name) VALUES (1, 'test')")
            db.execSQL("INSERT INTO account_setting (accountId, `key`, value) VALUES (1, 'k', 'v')")
        },
        validate = { db ->
            db.query("SELECT COUNT(*) FROM account").use { c ->
                c.moveToFirst()
                c.getInt(0) shouldBe 0
            }
            db.query("SELECT COUNT(*) FROM account_setting").use { c ->
                c.moveToFirst()
                c.getInt(0) shouldBe 0
            }
        }
    )

}
