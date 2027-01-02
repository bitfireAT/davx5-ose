/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.sync

import android.accounts.Account
import at.bitfire.davdroid.accounts.AndroidAccountManager
import at.bitfire.davdroid.accounts.DbAccountId
import at.bitfire.davdroid.settings.AccountSettingsFactory
import at.bitfire.davdroid.sync.worker.SyncWorkerManager
import io.mockk.every
import io.mockk.impl.annotations.MockK
import io.mockk.impl.annotations.RelaxedMockK
import io.mockk.junit4.MockKRule
import io.mockk.verify
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class AutomaticSyncManagerTest {

    @get:Rule
    val mockKRule = MockKRule(this)

    @MockK
    lateinit var accountSettingsFactory: AccountSettingsFactory

    @MockK
    lateinit var androidAccountManager: AndroidAccountManager

    @RelaxedMockK
    lateinit var syncFrameworkSettingsUpdater: SyncFrameworkSettingsUpdater

    @RelaxedMockK
    lateinit var workerManager: SyncWorkerManager

    private val accountId = DbAccountId(1)
    private val account = Account("test", "test")

    private val manager by lazy {
        AutomaticSyncManager(
            accountSettingsFactory = accountSettingsFactory,
            androidAccountManager = androidAccountManager,
            syncFrameworkSettingsUpdater = syncFrameworkSettingsUpdater,
            workerManager = workerManager
        )
    }

    @Test
    fun `updateAutomaticSync() passes Android account for all data types`() {
        every { androidAccountManager.getAndroidAccount(accountId) } returns account

        manager.updateAutomaticSync(accountId)

        verify(exactly = 1) { androidAccountManager.getAndroidAccount(accountId) }
        for (dataType in SyncDataType.entries)
            verify(exactly = 1) { syncFrameworkSettingsUpdater.update(accountId, account, dataType) }
    }

    @Test
    fun `updateAutomaticSync() without Android account only updates address books`() {
        every { androidAccountManager.getAndroidAccount(accountId) } returns null

        manager.updateAutomaticSync(accountId)

        verify(exactly = 1) { syncFrameworkSettingsUpdater.updateAddressBooks(accountId) }
        verify(exactly = 0) { syncFrameworkSettingsUpdater.update(any(), any(), any()) }
    }

    @Test
    fun `updateAutomaticSync() with data type passes Android account`() {
        every { androidAccountManager.getAndroidAccount(accountId) } returns account

        manager.updateAutomaticSync(accountId, SyncDataType.EVENTS)

        verify(exactly = 1) { syncFrameworkSettingsUpdater.update(accountId, account, SyncDataType.EVENTS) }
    }

    @Test
    fun `updateAutomaticSync() for contacts without Android account updates address books`() {
        every { androidAccountManager.getAndroidAccount(accountId) } returns null

        manager.updateAutomaticSync(accountId, SyncDataType.CONTACTS)

        verify(exactly = 1) { syncFrameworkSettingsUpdater.updateAddressBooks(accountId) }
    }

    @Test
    fun `updateAutomaticSync() for events without Android account doesn't update sync framework settings`() {
        every { androidAccountManager.getAndroidAccount(accountId) } returns null

        manager.updateAutomaticSync(accountId, SyncDataType.EVENTS)

        verify(exactly = 0) { syncFrameworkSettingsUpdater.updateAddressBooks(any()) }
        verify(exactly = 0) { syncFrameworkSettingsUpdater.update(any(), any(), any()) }
    }

}
