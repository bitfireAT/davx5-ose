/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.accounts.check

import android.accounts.AccountManager
import android.content.Context
import app.cash.turbine.test
import at.bitfire.davdroid.R
import at.bitfire.davdroid.accounts.AndroidAccountManager
import at.bitfire.davdroid.db.AppDatabase
import at.bitfire.davdroid.repository.DbAccountRepository
import at.bitfire.davdroid.sync.account.TestAccount
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import io.kotest.assertions.assertSoftly
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.collections.shouldNotContain
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.util.logging.Logger
import javax.inject.Inject

@HiltAndroidTest
class DefaultAccountStatusProviderTest {

    @get:Rule
    val hiltRule = HiltAndroidRule(this)

    @Inject
    lateinit var accountManager: AccountManager

    @Inject @ApplicationContext
    lateinit var context: Context

    @Inject
    lateinit var db: AppDatabase

    @Inject
    internal lateinit var dbAccountRepository: DbAccountRepository

    @Inject
    lateinit var logger: Logger

    lateinit var accountStatusProvider: AccountStatusProvider

    @Before
    fun setUp() {
        hiltRule.inject()

        // real IO dispatcher because the injected test dispatcher doesn't run without advancing its scheduler
        val androidAccountManager = AndroidAccountManager(
            accountManager = { accountManager },
            context = context,
            database = db,
            ioDispatcher = Dispatchers.IO,
            logger = logger
        )

        accountStatusProvider = DefaultAccountStatusProvider(
            accountStatusMapper = AccountStatusMapper(androidAccountManager),
            androidAccountManager = androidAccountManager,
            dbAccountRepository = dbAccountRepository,
        )
    }

    @After
    fun tearDown() {
        for (type in arrayOf(R.string.account_type, R.string.account_type_db))
            for (account in accountManager.getAccountsByType(context.getString(type)))
                accountManager.removeAccountExplicitly(account)
    }


    @Test
    fun getAccountStatusFlow_UpdatesWhenAccountIsAdded() = runTest {
        accountStatusProvider.getAccountStatusFlow().test {
            awaitItem().keys.map { it.name }.shouldNotContain("New Account")

            TestAccount.create(accountName = "New account")

            awaitItem().values.shouldContain(AccountStatus.Legacy)
        }
    }

    @Test
    fun getAccountStatusFlow_UpdatesWhenAccountIsRenamed() = runTest {
        val account = TestAccount.create(accountName = "Old name")

        accountStatusProvider.getAccountStatusFlow().test {
            awaitItem().keys.shouldContain(account)

            TestAccount.rename(account, "New name")

            assertSoftly(awaitItem().keys) { accounts ->
                val accountNames = accounts.map { it.name }
                accountNames.shouldContain("New name")
                accountNames.shouldNotContain("Old name")
            }
        }
    }

    @Test
    fun getAccountStatusFlow_UpdatesWhenAccountIsRemoved() = runTest {
        val account = TestAccount.create(accountName = "Removed account")

        accountStatusProvider.getAccountStatusFlow().test {
            awaitItem().keys.shouldContain(account)

            TestAccount.remove(account)

            awaitItem().keys.map { it.name }.shouldNotContain("Removed account")
        }
    }
}
