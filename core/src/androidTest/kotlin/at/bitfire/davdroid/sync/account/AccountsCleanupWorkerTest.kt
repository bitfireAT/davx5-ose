/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.sync.account

import android.accounts.Account
import android.accounts.AccountManager
import android.content.Context
import android.os.Bundle
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.testing.TestListenableWorkerBuilder
import at.bitfire.davdroid.R
import at.bitfire.davdroid.TestUtils
import at.bitfire.davdroid.accounts.AndroidAccountManager
import at.bitfire.davdroid.accounts.DbAccountId
import at.bitfire.davdroid.accounts.LegacyAccount
import at.bitfire.davdroid.accounts.check.AccountProblemDetector
import at.bitfire.davdroid.db.AppDatabase
import at.bitfire.davdroid.db.DbAccount
import at.bitfire.davdroid.db.Service
import at.bitfire.davdroid.di.AccountProblemDetectorModule
import at.bitfire.davdroid.resource.local.AddressBookAccountManager
import at.bitfire.davdroid.settings.SettingsManager
import at.bitfire.davdroid.ui.NotificationRegistry
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.android.testing.BindValue
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.UninstallModules
import io.mockk.impl.annotations.MockK
import io.mockk.junit4.MockKRule
import io.mockk.verify
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import javax.inject.Inject

@HiltAndroidTest
@UninstallModules(AccountProblemDetectorModule::class)
class AccountsCleanupWorkerTest {

    @get:Rule
    val hiltRule = HiltAndroidRule(this)

    @get:Rule
    val mockKRule = MockKRule(this)

    @Inject
    lateinit var accountManager: AccountManager

    @Inject
    lateinit var accountsCleanupWorkerFactory: AccountsCleanupWorker.Factory

    @Inject
    lateinit var addressBookAccountManager: AddressBookAccountManager

    @Inject @ApplicationContext
    lateinit var context: Context

    @Inject
    lateinit var db: AppDatabase

    @Inject
    lateinit var settingsManager: SettingsManager

    @Inject
    lateinit var workerFactory: HiltWorkerFactory

    private val fakeAccountProblemDetector = FakeAccountProblemDetector()

    @BindValue
    val accountProblemDetector: AccountProblemDetector = fakeAccountProblemDetector

    @BindValue @MockK(relaxed = true)
    lateinit var notificationRegistry: NotificationRegistry

    lateinit var addressBookAccountType: String
    lateinit var addressBookAccount: Account
    lateinit var dbAndroidAccount: Account
    lateinit var service: Service

    @Before
    fun setUp() {
        hiltRule.inject()
        TestUtils.setUpWorkManager(context, workerFactory)

        service = createTestService()

        addressBookAccountType = context.getString(R.string.account_type_address_book)
        addressBookAccount = Account("Fancy address book account", addressBookAccountType)
        dbAndroidAccount = Account("Fancy DB account", context.getString(R.string.account_type_db))
    }

    @After
    fun tearDown() {
        // Remove the account here in any case; Nice to have when the test fails
        db.dbAccountDao().deleteAllBlocking()
        accountManager.removeAccountExplicitly(addressBookAccount)
        accountManager.removeAccountExplicitly(dbAndroidAccount)
    }


    @Test
    fun testDoWork_keepsOrphanedDbAndroidAccount() = runTest {
        // Android account linked to a DB account that doesn't exist; may have unsynced data, so only the user may delete it
        assertTrue(accountManager.addAccountExplicitly(dbAndroidAccount, null, null))
        accountManager.setUserData(dbAndroidAccount, AndroidAccountManager.USER_DATA_SYSTEM_ACCOUNT_ID, "999")

        val worker = TestListenableWorkerBuilder<AccountsCleanupWorker>(context)
            .setWorkerFactory(workerFactory)
            .build()
        worker.doWork()

        assertTrue(accountManager.accounts.contains(dbAndroidAccount))
    }

    @Test
    fun testDoWork_notifiesAboutAccountProblems() = runTest {
        accountProblemDetectorWillReportProblem()

        val worker = TestListenableWorkerBuilder<AccountsCleanupWorker>(context)
            .setWorkerFactory(workerFactory)
            .build()
        worker.doWork()

        verify { notificationRegistry.notifyAccountsCheck() }
    }

    @Test
    fun testDoWork_doesntNotifyWithoutAccountProblems() = runTest {
        accountProblemDetectorWillReportProblem(false)

        val worker = TestListenableWorkerBuilder<AccountsCleanupWorker>(context)
            .setWorkerFactory(workerFactory)
            .build()
        worker.doWork()

        verify(exactly = 0) { notificationRegistry.notifyAccountsCheck() }
    }

    @Test
    fun testDoWork_cancelsNotificationWithoutAccountProblems() = runTest {
        accountProblemDetectorWillReportProblem(false)
        val worker = TestListenableWorkerBuilder<AccountsCleanupWorker>(context)
            .setWorkerFactory(workerFactory)
            .build()

        worker.doWork()

        verify { notificationRegistry.cancelAccountsCheck() }
    }


    @Test
    fun testCleanUpServices_noAccount() = runTest {
        // Insert service that reference to invalid account
        db.serviceDao()
            .insertOrReplaceBlocking(
                Service(
                    id = 1,
                    accountName = "test",
                    type = Service.TYPE_CALDAV,
                    principal = null
                )
            )
        assertNotNull(db.serviceDao().getBlocking(1))

        // Create worker and run the method
        val worker = TestListenableWorkerBuilder<AccountsCleanupWorker>(context)
            .setWorkerFactory(workerFactory)
            .build()
        worker.cleanUpServices()

        // Verify that service is deleted
        assertNull(db.serviceDao().getBlocking(1))
    }

    @Test
    fun testCleanUpServices_oneAccount() = runTest {
        TestAccount.provide { existingAccount ->
            // Insert services, one that reference the existing account and one that references an invalid account
            db.serviceDao()
                .insertOrReplaceBlocking(
                    Service(
                        id = 1,
                        accountName = existingAccount.name,
                        type = Service.TYPE_CALDAV,
                        principal = null
                    )
                )
            assertNotNull(db.serviceDao().getBlocking(1))

            db.serviceDao()
                .insertOrReplaceBlocking(
                    Service(
                        id = 2,
                        accountName = "not existing",
                        type = Service.TYPE_CARDDAV,
                        principal = null
                    )
                )
            assertNotNull(db.serviceDao().getBlocking(2))

            // Create worker and run the method
            val worker = TestListenableWorkerBuilder<AccountsCleanupWorker>(context)
                .setWorkerFactory(workerFactory)
                .build()
            worker.cleanUpServices()

            // Verify that one service is deleted and the other one is kept
            assertNotNull(db.serviceDao().getBlocking(1))
            assertNull(db.serviceDao().getBlocking(2))
        }
    }


    @Test
    fun testCleanUpAddressBooks_deletesAddressBookWithoutAccount() = runTest {
        // Create address book account without corresponding account
        assertTrue(accountManager.addAccountExplicitly(addressBookAccount, null, null))
        assertEquals(listOf(addressBookAccount), accountManager.getAccountsByType(addressBookAccountType).toList())

        // Create worker and run the method
        val worker = TestListenableWorkerBuilder<AccountsCleanupWorker>(context)
            .setWorkerFactory(workerFactory)
            .build()
        worker.cleanUpAddressBooks()

        // Verify account was deleted
        assertTrue(accountManager.getAccountsByType(addressBookAccountType).isEmpty())
    }

    @Test
    fun testCleanUpAddressBooks_deletesAddressBookLinkingNonExistentDbAccount() = runTest {
        // Create address book account linking a non-existent DB account
        val id = db.dbAccountDao().insertBlocking(DbAccount(name = "irrelevant", systemAccountId = "systemAccountId"))
        addressBookAccountManager.create(DbAccountId(id), addressBookAccount.name, collectionId = 1)
        db.dbAccountDao().deleteAllBlocking()

        // Create worker and run the method
        val worker = TestListenableWorkerBuilder<AccountsCleanupWorker>(context)
            .setWorkerFactory(workerFactory)
            .build()
        worker.cleanUpAddressBooks()

        // Verify account was deleted
        assertTrue(accountManager.getAccountsByType(addressBookAccountType).isEmpty())
    }

    @Test
    fun testCleanUpAddressBooks_keepsAddressBookWithDbAccount() = runTest {
        val dbAccountId = db.dbAccountDao().insertBlocking(DbAccount(name = dbAndroidAccount.name, systemAccountId = "irrelevant"))
        assertTrue(accountManager.addAccountExplicitly(dbAndroidAccount, null, null))
        accountManager.setUserData(dbAndroidAccount, AndroidAccountManager.USER_DATA_SYSTEM_ACCOUNT_ID, dbAccountId.toString())
        addressBookAccountManager.create(DbAccountId(dbAccountId), addressBookAccount.name, collectionId = 1)

        // Create worker and run the method
        val worker = TestListenableWorkerBuilder<AccountsCleanupWorker>(context)
            .setWorkerFactory(workerFactory)
            .build()
        worker.cleanUpAddressBooks()

        // Verify account was _not_ deleted
        assertEquals(listOf(addressBookAccount), accountManager.getAccountsByType(addressBookAccountType).toList())
    }

    @Test
    fun testCleanUpAddressBooks_keepsAddressBookWithAccount() = runTest {
        TestAccount.provide { existingAccount ->
            // Create address book account _with_ corresponding account and verify
            assertTrue(accountManager.addAccountExplicitly(addressBookAccount, null, Bundle()))
            addressBookAccountManager.setAppAccount(addressBookAccount, LegacyAccount(existingAccount))
            assertEquals(listOf(addressBookAccount), accountManager.getAccountsByType(addressBookAccountType).toList())

            // Create worker and run the method
            val worker = TestListenableWorkerBuilder<AccountsCleanupWorker>(context)
                .setWorkerFactory(workerFactory)
                .build()
            worker.cleanUpAddressBooks()

            // Verify account was _not_ deleted
            assertEquals(listOf(addressBookAccount), accountManager.getAccountsByType(addressBookAccountType).toList())
        }
    }


    // helpers

    private fun createTestService(): Service {
        val service = Service(id=0, accountName="test", type=Service.TYPE_CARDDAV, principal = null)
        val serviceId = db.serviceDao().insertOrReplaceBlocking(service)
        return db.serviceDao().getBlocking(serviceId)!!
    }

    private fun accountProblemDetectorWillReportProblem(value: Boolean = true) {
        fakeAccountProblemDetector.hasProblem = value
    }
}

private class FakeAccountProblemDetector(
    var hasProblem: Boolean = false,
) : AccountProblemDetector {
    override suspend fun accountWithProblemExists(): Boolean = hasProblem
}
