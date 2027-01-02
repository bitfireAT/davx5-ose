/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.accounts

import android.accounts.Account
import android.accounts.AccountManager
import android.content.Context
import at.bitfire.davdroid.R
import at.bitfire.davdroid.db.AppDatabase
import at.bitfire.davdroid.db.DbAccount
import at.bitfire.davdroid.db.DbAccountDao
import at.bitfire.davdroid.resource.local.LocalCalendarStore
import at.bitfire.davdroid.sync.SyncFrameworkSettingsUpdater
import at.bitfire.davdroid.sync.TasksAppManager
import at.bitfire.davdroid.sync.account.AccountOperationFailedException
import at.bitfire.davdroid.sync.account.InvalidAccountException
import at.bitfire.davdroid.ui.NotificationRegistry
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.util.logging.Logger
import kotlin.uuid.Uuid

@RunWith(RobolectricTestRunner::class)
class AndroidAccountProviderTest {

    private val context: Context = RuntimeEnvironment.getApplication()
    private val accountManager = AccountManager.get(context)
    private val dbAccountType = context.getString(R.string.account_type_db)

    private val dbAccountDao = mockk<DbAccountDao>().also { dao ->
        coEvery { dao.get(any()) } returns null
        coEvery { dao.getFromSystemAccountId(any()) } returns null
    }
    private val database = mockk<AppDatabase> {
        every { dbAccountDao() } returns dbAccountDao
    }
    private val logger = mockk<Logger>(relaxed = true)
    private val notificationRegistry = mockk<NotificationRegistry>(relaxed = true)
    private val syncFrameworkSettingsUpdater = mockk<SyncFrameworkSettingsUpdater>(relaxed = true)

    private val androidAccountManager = AndroidAccountManager(
        accountManager = { accountManager },
        context = context,
        database = database,
        ioDispatcher = Dispatchers.IO,
        logger = logger
    )
    private val localCalendarStore = mockk<LocalCalendarStore>(relaxed = true)
    private val tasksAppManager = mockk<TasksAppManager>(relaxed = true)

    private val provider = AndroidAccountProvider(
        androidAccountManager = androidAccountManager,
        db = database,
        ioDispatcher = Dispatchers.IO,
        localCalendarStore = { localCalendarStore },
        logger = logger,
        notificationRegistry = notificationRegistry,
        syncFrameworkSettingsUpdater = { syncFrameworkSettingsUpdater },
        tasksAppManager = { tasksAppManager }
    )

    private fun addDbAccount(id: Long, name: String): DbAccount {
        val systemAccountId = Uuid.random().toHexDashString()
        val dbAccount = DbAccount(id, name, systemAccountId)
        coEvery { dbAccountDao.get(id) } returns dbAccount
        coEvery { dbAccountDao.getFromSystemAccountId(systemAccountId) } returns dbAccount
        return dbAccount
    }

    private fun addAndroidAccount(name: String, systemAccountId: String? = null): Account {
        val account = Account(name, dbAccountType)
        accountManager.addAccountExplicitly(account, null, null) shouldBe true
        if (systemAccountId != null)
            accountManager.setUserData(account, AndroidAccountManager.USER_DATA_SYSTEM_ACCOUNT_ID, systemAccountId)
        return account
    }

    @After
    fun tearDown() {
        for (type in arrayOf(dbAccountType, context.getString(R.string.account_type_address_book)))
            for (account in accountManager.getAccountsByType(type))
                accountManager.removeAccountExplicitly(account)
    }


    @Test
    fun `provide() returns Android account of legacy account`() = runTest {
        val legacy = Account("Legacy", context.getString(R.string.account_type))

        val result = provider.provide(LegacyAccount(legacy))

        result shouldBe legacy
    }

    @Test
    fun `provide() returns linked account`() = runTest {
        val dbAccount = addDbAccount(1, "DB Name")
        val linked = addAndroidAccount("DB Name", systemAccountId = dbAccount.systemAccountId)

        val result = provider.provide(DbAccountId(1))

        result shouldBe linked
    }

    @Test
    fun `provide() doesn't update sync framework settings when linked account exists`() = runTest {
        val dbAccount = addDbAccount(1, "DB Name")
        addAndroidAccount("DB Name", systemAccountId = dbAccount.systemAccountId)

        provider.provide(DbAccountId(1))

        verify(exactly = 0) { syncFrameworkSettingsUpdater.update(any(), any()) }
    }

    @Test
    fun `provide() creates linked account when missing`() = runTest {
        val dbAccount = addDbAccount(1, "DB Name")

        val result = provider.provide(DbAccountId(1))

        result shouldBe Account("DB Name", dbAccountType)
        androidAccountManager.getSystemAccountId(result) shouldBe dbAccount.systemAccountId
    }

    @Test
    fun `provide() updates sync framework settings when account is created`() = runTest {
        addDbAccount(1, "DB Name")

        provider.provide(DbAccountId(1))

        verify { syncFrameworkSettingsUpdater.update(DbAccountId(1), Account("DB Name", dbAccountType)) }
    }

    @Test
    fun `provide() throws InvalidAccountException and keeps unlinked account with same name`() = runTest {
        addDbAccount(1, "DB Name")
        val unlinked = addAndroidAccount("DB Name")

        shouldThrow<InvalidAccountException> {
            provider.provide(DbAccountId(1))
        }
        accountManager.accounts shouldContain unlinked
        androidAccountManager.getSystemAccountId(unlinked).shouldBeNull()
    }

    @Test
    fun `provide() throws InvalidAccountException and keeps account with same name that is linked to deleted DB account`() = runTest {
        addDbAccount(1, "DB Name")
        val orphan = addAndroidAccount("DB Name", systemAccountId = "orphaned")

        shouldThrow<InvalidAccountException> {
            provider.provide(DbAccountId(1))
        }
        accountManager.accounts shouldContain orphan
        androidAccountManager.getSystemAccountId(orphan) shouldBe "orphaned"
    }

    @Test
    fun `provide() notifies about account problems when account with same name is orphaned`() = runTest {
        addDbAccount(1, "DB Name")
        addAndroidAccount("DB Name", systemAccountId = "orphaned")

        shouldThrow<InvalidAccountException> {
            provider.provide(DbAccountId(1))
        }
        verify { notificationRegistry.notifyAccountsCheck() }
    }

    @Test
    fun `provide() creates linked account after account with same name has been removed`() = runTest {
        val dbAccount = addDbAccount(1, "DB Name")
        val orphan = addAndroidAccount("DB Name", systemAccountId = "orphaned")
        shouldThrow<InvalidAccountException> {
            provider.provide(DbAccountId(1))
        }
        androidAccountManager.removeAccount(orphan)

        val result = provider.provide(DbAccountId(1))

        result shouldBe Account("DB Name", dbAccountType)
        androidAccountManager.getSystemAccountId(result) shouldBe dbAccount.systemAccountId
    }

    @Test
    fun `provide() renames account with same name out of the way when it belongs to renamed DB account`() = runTest {
        val dbAccount1 = addDbAccount(1, "Old Name")
        val dbAccount2 = addDbAccount(2, "New Name") // DB account 2 was renamed from "Old Name", Android account not yet
        addAndroidAccount("Old Name", systemAccountId = dbAccount2.systemAccountId)

        val result = provider.provide(DbAccountId(1))

        result shouldBe Account("Old Name", dbAccountType)
        androidAccountManager.getSystemAccountId(result) shouldBe dbAccount1.systemAccountId
        androidAccountManager.getSystemAccountId(Account("New Name", dbAccountType)) shouldBe dbAccount2.systemAccountId
        accountManager.getAccountsByType(dbAccountType) shouldHaveSize 2
    }

    @Test
    fun `provide() doesn't notify about account problems when account with same name belongs to renamed DB account`() = runTest {
        addDbAccount(1, "Old Name")
        val dbAccount2 = addDbAccount(2, "New Name")
        addAndroidAccount("Old Name", systemAccountId = dbAccount2.systemAccountId)

        provider.provide(DbAccountId(1))

        verify(exactly = 0) { notificationRegistry.notifyAccountsCheck() }
    }

    @Test
    fun `provide() throws AccountOperationFailedException when account with same name belongs to DB account with same name`() = runTest {
        addDbAccount(1, "DB Name")
        val dbAccount2 = addDbAccount(2, "DB Name")
        val other = addAndroidAccount("DB Name", systemAccountId = dbAccount2.systemAccountId)

        shouldThrow<AccountOperationFailedException> {
            provider.provide(DbAccountId(1))
        }
        accountManager.getAccountsByType(dbAccountType).toList() shouldBe listOf(other)
    }

    @Test
    fun `provide() throws InvalidAccountException when DB account does not exist`() = runTest {
        shouldThrow<InvalidAccountException> {
            provider.provide(DbAccountId(1))
        }
    }


    // rename

    @Test
    fun `provide() renames linked account when DB name differs`() = runTest {
        val dbAccount = addDbAccount(1, "New Name")
        addAndroidAccount("Old Name", systemAccountId = dbAccount.systemAccountId)

        val result = provider.provide(DbAccountId(1))

        result shouldBe Account("New Name", dbAccountType)
        androidAccountManager.getSystemAccountId(result) shouldBe dbAccount.systemAccountId
        accountManager.getAccountsByType(dbAccountType).toList() shouldBe listOf(result)
    }

    @Test
    fun `provide() updates sync framework settings when account is renamed`() = runTest {
        val dbAccount = addDbAccount(1, "New Name")
        addAndroidAccount("Old Name", systemAccountId = dbAccount.systemAccountId)

        provider.provide(DbAccountId(1))

        verify { syncFrameworkSettingsUpdater.update(DbAccountId(1), Account("New Name", dbAccountType)) }
    }

    @Test
    fun `provide() replaces orphaned account with new name when renaming`() = runTest {
        val dbAccount = addDbAccount(1, "New Name")
        addAndroidAccount("Old Name", systemAccountId = dbAccount.systemAccountId)
        addAndroidAccount("New Name", systemAccountId = "orphaned")

        val result = provider.provide(DbAccountId(1))

        result shouldBe Account("New Name", dbAccountType)
        androidAccountManager.getSystemAccountId(result) shouldBe dbAccount.systemAccountId
    }

    @Test
    fun `provide() renames other account out of the way when new name is still its Android name`() = runTest {
        val dbAccount1 = addDbAccount(1, "New Name")
        val dbAccount2 = addDbAccount(2, "Other")
        addAndroidAccount("Old Name", systemAccountId = dbAccount1.systemAccountId)
        addAndroidAccount("New Name", systemAccountId = dbAccount2.systemAccountId)  // DB account 2 was renamed, Android account not yet

        val result = provider.provide(DbAccountId(1))

        result shouldBe Account("New Name", dbAccountType)
        androidAccountManager.getSystemAccountId(result) shouldBe dbAccount1.systemAccountId
        androidAccountManager.getSystemAccountId(Account("Other", dbAccountType)) shouldBe dbAccount2.systemAccountId
    }

    @Test
    fun `provide() resolves swapped names of two accounts`() = runTest {
        val dbAccount1 = addDbAccount(1, "B")
        val dbAccount2 = addDbAccount(2, "A")
        addAndroidAccount("A", systemAccountId = dbAccount1.systemAccountId)
        addAndroidAccount("B", systemAccountId = dbAccount2.systemAccountId)

        val result = provider.provide(DbAccountId(1))

        result shouldBe Account("B", dbAccountType)
        androidAccountManager.getSystemAccountId(result) shouldBe dbAccount1.systemAccountId
        androidAccountManager.getSystemAccountId(Account("A", dbAccountType)) shouldBe dbAccount2.systemAccountId
        accountManager.getAccountsByType(dbAccountType) shouldHaveSize 2
    }

    @Test
    fun `provide() updates sync framework settings of both accounts when names are swapped`() = runTest {
        val dbAccount1 = addDbAccount(1, "B")
        val dbAccount2 = addDbAccount(2, "A")
        addAndroidAccount("A", systemAccountId = dbAccount1.systemAccountId)
        addAndroidAccount("B", systemAccountId = dbAccount2.systemAccountId)

        provider.provide(DbAccountId(1))

        verify { syncFrameworkSettingsUpdater.update(DbAccountId(1), Account("B", dbAccountType)) }
        verify { syncFrameworkSettingsUpdater.update(DbAccountId(2), Account("A", dbAccountType)) }
    }

    @Test
    fun `provide() throws AccountOperationFailedException when new name is used by other DB account with same name`() = runTest {
        val dbAccount1 = addDbAccount(1, "New Name")
        val dbAccount2 = addDbAccount(2, "New Name")
        val old = addAndroidAccount("Old Name", systemAccountId = dbAccount1.systemAccountId)
        addAndroidAccount("New Name", systemAccountId = dbAccount2.systemAccountId)

        shouldThrow<AccountOperationFailedException> {
            provider.provide(DbAccountId(1))
        }
        accountManager.getAccountsByType(dbAccountType) shouldContain old
    }

    @Test
    fun `provide() doesn't fail when updating sync framework settings fails`() = runTest {
        val dbAccount = addDbAccount(1, "New Name")
        addAndroidAccount("Old Name", systemAccountId = dbAccount.systemAccountId)
        every { syncFrameworkSettingsUpdater.update(any(), any()) } throws RuntimeException("test")

        val result = provider.provide(DbAccountId(1))

        result shouldBe Account("New Name", dbAccountType)
    }

    @Test
    fun `provide() wraps unexpected exceptions in AccountOperationFailedException`() = runTest {
        addDbAccount(1, "DB Name")
        coEvery { dbAccountDao.get(1) } throws IllegalStateException("test")

        shouldThrow<AccountOperationFailedException> {
            provider.provide(DbAccountId(1))
        }
    }

}
