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
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.util.logging.Logger
import kotlin.test.assertFailsWith

@RunWith(RobolectricTestRunner::class)
class AndroidAccountProviderTest {

    private val context: Context = RuntimeEnvironment.getApplication()
    private val accountManager = AccountManager.get(context)
    private val dbAccountType = context.getString(R.string.account_type_db)

    private val dbAccountDao = mockk<DbAccountDao>().also { dao ->
        coEvery { dao.get(any()) } returns null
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

    private fun addDbAccount(id: String, name: String) {
        coEvery { dbAccountDao.get(id) } returns DbAccount(id, name)
    }

    private fun addAndroidAccount(name: String, linkedId: String? = null): Account {
        val account = Account(name, dbAccountType)
        assertTrue(accountManager.addAccountExplicitly(account, null, null))
        if (linkedId != null)
            accountManager.setUserData(account, AndroidAccountManager.USER_DATA_ACCOUNT_ID, linkedId)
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

        assertEquals(legacy, result)
    }

    @Test
    fun `provide() returns linked account`() = runTest {
        addDbAccount("1", "DB Name")
        val linked = addAndroidAccount("DB Name", linkedId = "1")

        val result = provider.provide(DbAccountId("1"))

        assertEquals(linked, result)
    }

    @Test
    fun `provide() doesn't update sync framework settings when linked account exists`() = runTest {
        addDbAccount("1", "DB Name")
        addAndroidAccount("DB Name", linkedId = "1")

        provider.provide(DbAccountId("1"))

        verify(exactly = 0) { syncFrameworkSettingsUpdater.update(any()) }
    }

    @Test
    fun `provide() creates linked account when missing`() = runTest {
        addDbAccount("1", "DB Name")

        val result = provider.provide(DbAccountId("1"))

        assertEquals(Account("DB Name", dbAccountType), result)
        assertEquals("1", androidAccountManager.getLinkedDbAccountId(result))
    }

    @Test
    fun `provide() updates sync framework settings when account is created`() = runTest {
        addDbAccount("1", "DB Name")

        val result = provider.provide(DbAccountId("1"))

        verify { syncFrameworkSettingsUpdater.update(DbAccountId("1")) }
    }

    @Test
    fun `provide() throws InvalidAccountException and keeps unlinked account with same name`() = runTest {
        addDbAccount("1", "DB Name")
        val unlinked = addAndroidAccount("DB Name")

        assertFailsWith<InvalidAccountException> {
            provider.provide(DbAccountId("1"))
        }
        assertTrue(accountManager.accounts.contains(unlinked))
        assertNull(androidAccountManager.getLinkedDbAccountId(unlinked))
    }

    @Test
    fun `provide() throws InvalidAccountException and keeps account with same name that is linked to deleted DB account`() = runTest {
        addDbAccount("1", "DB Name")
        val orphan = addAndroidAccount("DB Name", linkedId = "99")

        assertFailsWith<InvalidAccountException> {
            provider.provide(DbAccountId("1"))
        }
        assertTrue(accountManager.accounts.contains(orphan))
        assertEquals("99", androidAccountManager.getLinkedDbAccountId(orphan))
    }

    @Test
    fun `provide() notifies about account problems when account with same name is orphaned`() = runTest {
        addDbAccount("1", "DB Name")
        addAndroidAccount("DB Name", linkedId = "99")

        assertFailsWith<InvalidAccountException> {
            provider.provide(DbAccountId("1"))
        }
        verify { notificationRegistry.notifyAccountsCheck() }
    }

    @Test
    fun `provide() creates linked account after account with same name has been removed`() = runTest {
        addDbAccount("1", "DB Name")
        val orphan = addAndroidAccount("DB Name", linkedId = "99")
        assertFailsWith<InvalidAccountException> {
            provider.provide(DbAccountId("1"))
        }
        androidAccountManager.removeAccount(orphan)

        val result = provider.provide(DbAccountId("1"))

        assertEquals(Account("DB Name", dbAccountType), result)
        assertEquals("1", androidAccountManager.getLinkedDbAccountId(result))
    }

    @Test
    fun `provide() renames account with same name out of the way when it belongs to renamed DB account`() = runTest {
        addDbAccount("1", "Old Name")
        addDbAccount("2", "New Name")      // DB account 2 was renamed from "Old Name", Android account not yet
        addAndroidAccount("Old Name", linkedId = "2")

        val result = provider.provide(DbAccountId("1"))

        assertEquals(Account("Old Name", dbAccountType), result)
        assertEquals("1", androidAccountManager.getLinkedDbAccountId(result))
        assertEquals("2", androidAccountManager.getLinkedDbAccountId(Account("New Name", dbAccountType)))
        assertEquals(2, accountManager.getAccountsByType(dbAccountType).size)
    }

    @Test
    fun `provide() doesn't notify about account problems when account with same name belongs to renamed DB account`() = runTest {
        addDbAccount("1", "Old Name")
        addDbAccount("2", "New Name")
        addAndroidAccount("Old Name", linkedId = "2")

        provider.provide(DbAccountId("1"))

        verify(exactly = 0) { notificationRegistry.notifyAccountsCheck() }
    }

    @Test
    fun `provide() throws AccountOperationFailedException when account with same name belongs to DB account with same name`() = runTest {
        addDbAccount("1", "DB Name")
        addDbAccount("2", "DB Name")
        val other = addAndroidAccount("DB Name", linkedId = "2")

        assertFailsWith<AccountOperationFailedException> {
            provider.provide(DbAccountId("1"))
        }
        assertEquals(listOf(other), accountManager.getAccountsByType(dbAccountType).toList())
    }

    @Test
    fun `provide() throws InvalidAccountException when DB account does not exist`() = runTest {
        assertFailsWith<InvalidAccountException> {
            provider.provide(DbAccountId("1"))
        }
    }


    // rename

    @Test
    fun `provide() renames linked account when DB name differs`() = runTest {
        addDbAccount("1", "New Name")
        addAndroidAccount("Old Name", linkedId = "1")

        val result = provider.provide(DbAccountId("1"))

        assertEquals(Account("New Name", dbAccountType), result)
        assertEquals("1", androidAccountManager.getLinkedDbAccountId(result))
        assertEquals(listOf(result), accountManager.getAccountsByType(dbAccountType).toList())
    }

    @Test
    fun `provide() updates sync framework settings when account is renamed`() = runTest {
        addDbAccount("1", "New Name")
        addAndroidAccount("Old Name", linkedId = "1")

        provider.provide(DbAccountId("1"))

        verify { syncFrameworkSettingsUpdater.update(DbAccountId("1")) }
    }

    @Test
    fun `provide() replaces orphaned account with new name when renaming`() = runTest {
        addDbAccount("1", "New Name")
        addAndroidAccount("Old Name", linkedId = "1")
        addAndroidAccount("New Name", linkedId = "99")

        val result = provider.provide(DbAccountId("1"))

        assertEquals(Account("New Name", dbAccountType), result)
        assertEquals("1", androidAccountManager.getLinkedDbAccountId(result))
    }

    @Test
    fun `provide() renames other account out of the way when new name is still its Android name`() = runTest {
        addDbAccount("1", "New Name")
        addDbAccount("2", "Other")
        addAndroidAccount("Old Name", linkedId = "1")
        addAndroidAccount("New Name", linkedId = "2")     // DB account 2 was renamed, Android account not yet

        val result = provider.provide(DbAccountId("1"))

        assertEquals(Account("New Name", dbAccountType), result)
        assertEquals("1", androidAccountManager.getLinkedDbAccountId(result))
        val other = Account("Other", dbAccountType)
        assertEquals("2", androidAccountManager.getLinkedDbAccountId(other))
    }

    @Test
    fun `provide() resolves swapped names of two accounts`() = runTest {
        addDbAccount("1", "B")
        addDbAccount("2", "A")
        addAndroidAccount("A", linkedId = "1")
        addAndroidAccount("B", linkedId = "2")

        val result = provider.provide(DbAccountId("1"))

        assertEquals(Account("B", dbAccountType), result)
        assertEquals("1", androidAccountManager.getLinkedDbAccountId(result))
        assertEquals("2", androidAccountManager.getLinkedDbAccountId(Account("A", dbAccountType)))
        assertEquals(2, accountManager.getAccountsByType(dbAccountType).size)
    }

    @Test
    fun `provide() throws AccountOperationFailedException when new name is used by other DB account with same name`() = runTest {
        addDbAccount("1", "New Name")
        addDbAccount("2", "New Name")
        val old = addAndroidAccount("Old Name", linkedId = "1")
        addAndroidAccount("New Name", linkedId = "2")

        assertFailsWith<AccountOperationFailedException> {
            provider.provide(DbAccountId("1"))
        }
        assertTrue(accountManager.getAccountsByType(dbAccountType).contains(old))
    }

    @Test
    fun `provide() doesn't fail when updating sync framework settings fails`() = runTest {
        addDbAccount("1", "New Name")
        addAndroidAccount("Old Name", linkedId = "1")
        every { syncFrameworkSettingsUpdater.update(any()) } throws RuntimeException("test")

        val result = provider.provide(DbAccountId("1"))

        assertEquals(Account("New Name", dbAccountType), result)
    }

    @Test
    fun `provide() wraps unexpected exceptions in AccountOperationFailedException`() = runTest {
        addDbAccount("1", "DB Name")
        coEvery { dbAccountDao.get("1") } throws IllegalStateException("test")

        assertFailsWith<AccountOperationFailedException> {
            provider.provide(DbAccountId("1"))
        }
    }

}
