/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.sync

import android.accounts.Account
import android.provider.CalendarContract
import android.provider.ContactsContract
import at.bitfire.davdroid.accounts.DbAccountId
import at.bitfire.davdroid.db.Service
import at.bitfire.davdroid.repository.DavServiceRepository
import at.bitfire.davdroid.resource.local.LocalAddressBook
import at.bitfire.davdroid.resource.local.LocalAddressBookStore
import at.bitfire.davdroid.settings.AccountSettings
import at.bitfire.davdroid.settings.AccountSettingsFactory
import at.bitfire.davdroid.sync.adapter.SyncFrameworkIntegration
import at.bitfire.synctools.storage.LocalStorageClient
import at.bitfire.synctools.storage.TaskProvider
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.impl.annotations.RelaxedMockK
import io.mockk.junit4.MockKRule
import io.mockk.mockk
import io.mockk.verify
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.util.logging.Logger

@RunWith(RobolectricTestRunner::class)
class SyncFrameworkSettingsUpdaterTest {

    @get:Rule
    val mockKRule = MockKRule(this)

    @RelaxedMockK
    lateinit var addressBook: LocalAddressBook

    @RelaxedMockK
    lateinit var localStorageClient: LocalStorageClient

    private val accountId = DbAccountId(1)
    private val account = Account("test", "test")

    private val accountSettings = mockk<AccountSettings> {
        every { getSyncInterval(any()) } returns 3600L
    }
    private val accountSettingsFactory = mockk<AccountSettingsFactory> {
        every { createBlocking(accountId) } returns accountSettings
    }
    private val localAddressBookStore = mockk<LocalAddressBookStore> {
        every { acquireLocalStorageClient(any()) } answers { localStorageClient }
        every { getAll(accountId, any()) } answers { listOf(addressBook) }
    }
    private val serviceRepository = mockk<DavServiceRepository> {
        every { getByAccountIdAndTypeBlocking(accountId, any()) } returns mockk<Service>()
    }
    private val syncFramework = SyncFrameworkIntegration(logger = Logger.getLogger(javaClass.name))
    private val tasksAppManager = mockk<TasksAppManager> {
        every { currentProvider() } returns TaskProvider.ProviderName.OpenTasks
    }

    private val updater = SyncFrameworkSettingsUpdater(
        accountSettingsFactory = accountSettingsFactory,
        localAddressBookStore = localAddressBookStore,
        serviceRepository = serviceRepository,
        syncFramework = syncFramework,
        tasksAppManager = { tasksAppManager }
    )

    @Test
    fun `update() updates all data types`() {
        syncFramework.enableSyncOnContentChange(account, ContactsContract.AUTHORITY)
        syncFramework.disableSyncAbility(account, CalendarContract.AUTHORITY)
        syncFramework.disableSyncAbility(account, TaskProvider.ProviderName.OpenTasks.authority)

        updater.update(accountId, account)

        syncFramework.isSyncable(account, ContactsContract.AUTHORITY) shouldBe false
        syncFramework.syncsOnContentChange(account, CalendarContract.AUTHORITY) shouldBe true
        syncFramework.syncsOnContentChange(account, TaskProvider.ProviderName.OpenTasks.authority) shouldBe true
    }

    @Test
    fun `update() for contacts disables main account and updates address books`() {
        syncFramework.enableSyncOnContentChange(account, ContactsContract.AUTHORITY)

        updater.update(accountId, account, SyncDataType.CONTACTS)

        syncFramework.isSyncable(account, ContactsContract.AUTHORITY) shouldBe false
        verify { addressBook.updateSyncFrameworkSettings() }
    }

    @Test
    fun `update() for contacts without CardDAV service disables main account and doesn't update address books`() {
        every { serviceRepository.getByAccountIdAndTypeBlocking(accountId, Service.TYPE_CARDDAV) } returns null
        syncFramework.enableSyncOnContentChange(account, ContactsContract.AUTHORITY)

        updater.update(accountId, account, SyncDataType.CONTACTS)

        syncFramework.isSyncable(account, ContactsContract.AUTHORITY) shouldBe false
        verify(exactly = 0) { addressBook.updateSyncFrameworkSettings() }
    }

    @Test
    fun `update() for events enables content-triggered sync`() {
        syncFramework.disableSyncAbility(account, CalendarContract.AUTHORITY)

        updater.update(accountId, account, SyncDataType.EVENTS)

        syncFramework.isSyncable(account, CalendarContract.AUTHORITY) shouldBe true
        syncFramework.syncsOnContentChange(account, CalendarContract.AUTHORITY) shouldBe true
    }

    @Test
    fun `update() for events without CalDAV service disables sync`() {
        every { serviceRepository.getByAccountIdAndTypeBlocking(accountId, Service.TYPE_CALDAV) } returns null
        syncFramework.enableSyncOnContentChange(account, CalendarContract.AUTHORITY)

        updater.update(accountId, account, SyncDataType.EVENTS)

        syncFramework.isSyncable(account, CalendarContract.AUTHORITY) shouldBe false
    }

    @Test
    fun `update() for events without sync interval only disables content-triggered sync`() {
        every { accountSettings.getSyncInterval(SyncDataType.EVENTS) } returns null
        syncFramework.enableSyncOnContentChange(account, CalendarContract.AUTHORITY)

        updater.update(accountId, account, SyncDataType.EVENTS)

        syncFramework.isSyncable(account, CalendarContract.AUTHORITY) shouldBe true
        syncFramework.syncsOnContentChange(account, CalendarContract.AUTHORITY) shouldBe false
    }

    @Test
    fun `update() for tasks enables only the current tasks app`() {
        syncFramework.disableSyncAbility(account, TaskProvider.ProviderName.OpenTasks.authority)
        for (provider in TaskProvider.ProviderName.entries - TaskProvider.ProviderName.OpenTasks)
            syncFramework.enableSyncOnContentChange(account, provider.authority)

        updater.update(accountId, account, SyncDataType.TASKS)

        for (provider in TaskProvider.ProviderName.entries)
            syncFramework.isSyncable(account, provider.authority) shouldBe (provider == TaskProvider.ProviderName.OpenTasks)
        syncFramework.syncsOnContentChange(account, TaskProvider.ProviderName.OpenTasks.authority) shouldBe true
    }

    @Test
    fun `updateAddressBooks() updates address books`() {
        updater.updateAddressBooks(accountId)

        verify { addressBook.updateSyncFrameworkSettings() }
    }

    @Test
    fun `updateAddressBooks() without CardDAV service does nothing`() {
        every { serviceRepository.getByAccountIdAndTypeBlocking(accountId, Service.TYPE_CARDDAV) } returns null

        updater.updateAddressBooks(accountId)

        verify(exactly = 0) { addressBook.updateSyncFrameworkSettings() }
    }

}
