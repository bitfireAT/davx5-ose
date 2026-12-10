/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.repository

import android.accounts.Account
import android.accounts.AccountManager
import android.content.Context
import androidx.core.os.bundleOf
import androidx.hilt.work.HiltWorkerFactory
import at.bitfire.davdroid.R
import at.bitfire.davdroid.TestUtils
import at.bitfire.davdroid.accounts.AccountId
import at.bitfire.davdroid.accounts.AndroidAccountManager
import at.bitfire.davdroid.accounts.AndroidAccountNameTakenException
import at.bitfire.davdroid.accounts.DbAccountId
import at.bitfire.davdroid.accounts.LegacyAccount
import at.bitfire.davdroid.db.AppDatabase
import at.bitfire.davdroid.db.DbAccount
import at.bitfire.davdroid.resource.local.LocalAddressBookStore
import at.bitfire.davdroid.resource.local.LocalCalendarStore
import at.bitfire.davdroid.resource.local.LocalDataStore
import at.bitfire.davdroid.servicedetection.DavResourceFinder
import at.bitfire.davdroid.settings.AccountSettings
import at.bitfire.davdroid.sync.AutomaticSyncManager
import at.bitfire.davdroid.sync.SyncDataType
import at.bitfire.davdroid.sync.TasksAppManager
import at.bitfire.davdroid.sync.account.AccountsCleanupWorker
import at.bitfire.davdroid.sync.account.TestAccount
import at.bitfire.davdroid.sync.worker.SyncWorkerManager
import at.bitfire.synctools.vcard.GroupMethod
import com.davx5.feature.featureflags.api.FeatureFlagsProvider
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.android.testing.BindValue
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.assertions.throwables.shouldThrowWithMessage
import io.mockk.clearAllMocks
import io.mockk.coVerify
import io.mockk.every
import io.mockk.impl.annotations.MockK
import io.mockk.junit4.MockKRule
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.unmockkObject
import io.mockk.verify
import junit.framework.TestCase.assertEquals
import junit.framework.TestCase.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.util.logging.Logger
import javax.inject.Inject
import kotlin.uuid.Uuid

@HiltAndroidTest
class AccountRepositoryTest {

    @get:Rule
    val hiltRule = HiltAndroidRule(this)

    @get:Rule
    val mockKRule = MockKRule(this)

    // System under test

    @Inject
    lateinit var accountRepository: AccountRepository

    // Real injections

    @Inject
    lateinit var accountManager: AccountManager

    @Inject
    lateinit var androidAccountManager: AndroidAccountManager

    @Inject
    @ApplicationContext
    lateinit var context: Context

    @Inject
    lateinit var accountSettingsFactory: AccountSettings.Factory

    @Inject
    internal lateinit var appDatabase: AppDatabase

    @Inject
    internal lateinit var dbAccountRepository: DbAccountRepository

    @Inject
    internal lateinit var featureFlagProvider: FeatureFlagsProvider

    @Inject
    internal lateinit var legacyAccountRepository: LegacyAccountRepository

    @Inject
    internal lateinit var logger: Logger

    @Inject
    lateinit var workerFactory: HiltWorkerFactory

    // Dependency overrides

    @BindValue @MockK(relaxed = true)
    lateinit var automaticSyncManager: AutomaticSyncManager

    @BindValue @MockK(relaxed = true)
    lateinit var localAddressBookStore: LocalAddressBookStore

    @BindValue @MockK(relaxed = true)
    lateinit var localCalendarStore: LocalCalendarStore

    @BindValue @MockK(relaxed = true)
    lateinit var serviceRepository: DavServiceRepository

    @BindValue @MockK(relaxed = true)
    lateinit var syncWorkerManager: SyncWorkerManager

    @BindValue @MockK(relaxed = true)
    lateinit var tasksAppManager: TasksAppManager


    // Account setup
    private val newName = "Renamed Account"
    lateinit var accountType: String
    lateinit var accountId: LegacyAccount

    @Before
    fun setUp() {
        hiltRule.inject()
        TestUtils.setUpWorkManager(context, workerFactory)

        // Account setup
        accountType = context.getString(R.string.account_type)
        accountId = LegacyAccount(TestAccount.create())

        // AccountsCleanupWorker static mocking
        mockkObject(AccountsCleanupWorker)
        every { AccountsCleanupWorker.lockAccountsCleanup() } returns Unit
    }

    @After
    fun tearDown() {
        for (type in arrayOf(accountType, context.getString(R.string.account_type_db)))
            accountManager.getAccountsByType(type).forEach { account ->
                accountManager.removeAccountExplicitly(account)
            }

        unmockkObject(AccountsCleanupWorker)
        clearAllMocks()
    }


    // testCreate

    @Test
    fun testCreate_throwsAndroidAccountNameTakenWhenOrphanHasName() = runTest {
        createLinkedAndroidAccount(name = "Orphan", systemAccountId = "999")
        val newAccountSystem = mockk<FeatureFlagsProvider> {
            every { getFeatureFlag(any()).isEnabled } returns true
        }
        val accountRepository = createAccountRepository(featureFlagsProvider = newAccountSystem)

        shouldThrow<AndroidAccountNameTakenException> {
            accountRepository.create(
                accountName = "Orphan",
                credentials = null,
                config = DavResourceFinder.Configuration(cardDAV = null, calDAV = null, encountered401 = false),
                groupMethod = GroupMethod.GROUP_VCARDS,
                preconfigurationUrl = null
            )
        }
    }


    // testRename

    @Test
    fun testRename_checksForAlreadyExisting() = runTest {
        val existing = Account("Existing Account", accountType)
        accountManager.addAccountExplicitly(existing, null, null)

        shouldThrowWithMessage<IllegalArgumentException>("Account with name \"Existing Account\" already exists") {
            accountRepository.rename(accountId, existing.name)
        }
    }

    @Test
    fun testRename_locksAccountsCleanup() = runTest {
        accountRepository.rename(accountId, newName)

        verify { AccountsCleanupWorker.lockAccountsCleanup() }
    }

    @Test
    fun testRename_renamesAccountInAndroid() = runTest {
        accountRepository.rename(accountId, newName)

        val accountsAfter = accountManager.getAccountsByType(accountType)
        assertTrue(accountsAfter.any { it.name == newName })
    }

    @Test
    fun testRename_keepsOrphanedAndroidAccountWithNewName() = runTest {
        val dbAccountId = createDbAccountWithLinkedAndroidAccount(name = "DB Account")
        val orphan = createLinkedAndroidAccount(name = newName, systemAccountId = "999")

        val result = runCatching { accountRepository.rename(DbAccountId(dbAccountId), newName) }

        assertTrue(result.isFailure)
        assertTrue(accountManager.accounts.contains(orphan))
        assertEquals("999", accountManager.getUserData(orphan, AndroidAccountManager.USER_DATA_SYSTEM_ACCOUNT_ID))
    }

    @Test
    fun testRename_throwsAndroidAccountNameTakenWhenOrphanHasNewName() = runTest {
        val dbAccountId = createDbAccountWithLinkedAndroidAccount(name = "DB Account")
        createLinkedAndroidAccount(name = newName, systemAccountId = "999")

        shouldThrow<AndroidAccountNameTakenException> {
            accountRepository.rename(DbAccountId(dbAccountId), newName)
        }
    }

    @Test
    fun testRename_cancelsRunningSynchronizationOfOldAccount() = runTest {
        accountRepository.rename(accountId, newName)

        coVerify { syncWorkerManager.cancelAllWork(accountId) }
    }

    @Test
    fun testRename_disablesPeriodicSyncsForOldAccount() = runTest {
        accountRepository.rename(accountId, newName)

        for (dataType in SyncDataType.entries)
            coVerify(exactly = 1) {
                syncWorkerManager.disablePeriodic(accountId, dataType)
            }
    }

    @Test
    fun testRename_updatesAccountNameReferencesInDatabase() = runTest {
        accountRepository.rename(accountId, newName)

        coVerify { serviceRepository.renameAccount(accountId.androidAccount.name, newName) }
    }

    @Test
    fun testRename_updatesAddressBooks() = runTest {
        accountRepository.rename(accountId, newName)

        val newAccount = accountRepository.legacyAccountFromName(newName)
        coVerify { localAddressBookStore.updateAccount(accountId.androidAccount, newAccount, any()) }
    }

    @Test
    fun testRename_updatesCalendarEvents() = runTest {
        accountRepository.rename(accountId, newName)

        val newAccount = accountRepository.legacyAccountFromName(newName)
        coVerify { localCalendarStore.updateAccount(accountId.androidAccount, newAccount, any()) }
    }

    @Test
    fun testRename_updatesAccountNameOfLocalTasks() = runTest {
        val mockDataStore = mockk<LocalDataStore<*>>(relaxed = true)
        every { tasksAppManager.getDataStore() } returns mockDataStore

        accountRepository.rename(accountId, newName)

        val newAccount = accountRepository.legacyAccountFromName(newName)
        coVerify { mockDataStore.updateAccount(accountId.androidAccount, newAccount, any()) }
    }

    @Test
    fun testRename_updatesAutomaticSync() = runTest {
        val newAccountId = accountRepository.rename(accountId, newName)

        coVerify { automaticSyncManager.updateAutomaticSync(newAccountId) }
    }

    @Test
    fun testRename_releasesAccountsCleanupWorkerMutex() = runTest {
        accountRepository.rename(accountId, newName)

        verify { AccountsCleanupWorker.lockAccountsCleanup() }
        coVerify { serviceRepository.renameAccount(accountId.androidAccount.name, newName) }
    }

    @Test
    fun delete_should_delete_account() = runTest {
        val accountId = createAccount()

        accountRepository.delete(accountId)

        assertTrue(accountId !in accountRepository.getAllBlocking())
    }

    @Test
    fun delete_calls_OnBeforeDeleteListeners_before_deleting_the_account() = runTest {
        val accountId = createAccount()
        var listenerCalled = false
        val listener = OnBeforeDeleteListener { accountId ->
            assertTrue(accountId in accountRepository.getAllBlocking())
            listenerCalled = true
        }
        val accountRepository = createAccountRepository(listener)

        accountRepository.delete(accountId)

        assertTrue(listenerCalled)
        assertTrue(accountId !in accountRepository.getAllBlocking())
    }

    @Test
    fun exception_in_OnBeforeDeleteListener_should_be_caught() = runTest {
        val accountId = createAccount()
        var listenerCalled = false
        val listener = OnBeforeDeleteListener {
            listenerCalled = true
            error("Exception")
        }
        val accountRepository = createAccountRepository(listener)

        accountRepository.delete(accountId)

        assertTrue(listenerCalled)
        assertTrue(accountId !in accountRepository.getAllBlocking())
    }

    private suspend fun createAccount(): AccountId {
        return accountRepository.create(
            accountName = "name",
            credentials = null,
            config = DavResourceFinder.Configuration(
                cardDAV = null,
                calDAV = null,
                encountered401 = false,
            ),
            groupMethod = GroupMethod.GROUP_VCARDS,
            preconfigurationUrl = null,
        )!!
    }

    private suspend fun createDbAccountWithLinkedAndroidAccount(name: String): Long {
        val systemAccountId = Uuid.random().toHexDashString()
        val dbAccountId = appDatabase.dbAccountDao().insert(DbAccount(name = name, systemAccountId = systemAccountId))
        createLinkedAndroidAccount(name, systemAccountId)
        return dbAccountId
    }

    private fun createLinkedAndroidAccount(name: String, systemAccountId: String): Account {
        val account = Account(name, context.getString(R.string.account_type_db))
        accountManager.addAccountExplicitly(
            account,
            null,
            bundleOf(AndroidAccountManager.USER_DATA_SYSTEM_ACCOUNT_ID to systemAccountId)
        )
        return account
    }

    private fun createAccountRepository(
        listener: OnBeforeDeleteListener = OnBeforeDeleteListener {},
        featureFlagsProvider: FeatureFlagsProvider = featureFlagProvider
    ): AccountRepository {
        return AccountRepository(
            androidAccountManager = androidAccountManager,
            automaticSyncManager = { automaticSyncManager },
            context = context,
            db = appDatabase,
            dbAccountRepository = dbAccountRepository,
            featureFlagsProvider = featureFlagsProvider,
            ioDispatcher = Dispatchers.IO,
            legacyAccountRepository = legacyAccountRepository,
            localCalendarStore = { localCalendarStore },
            localAddressBookStore = { localAddressBookStore },
            logger = logger,
            onBeforeDeleteListeners = setOf(listener),
            serviceRepository = serviceRepository,
            syncWorkerManager = { syncWorkerManager },
            tasksAppManager = { tasksAppManager },
        )
    }
}
