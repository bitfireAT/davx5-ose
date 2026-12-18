/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.ui.account

import at.bitfire.davdroid.accounts.DbAccountId
import at.bitfire.davdroid.settings.AccountSettings
import at.bitfire.davdroid.settings.AccountSettingsFactory
import at.bitfire.davdroid.settings.Credentials
import at.bitfire.davdroid.sync.AutomaticSyncManager
import at.bitfire.davdroid.sync.ResyncType
import at.bitfire.davdroid.sync.SyncDataType
import at.bitfire.davdroid.sync.worker.SyncWorkerManager
import io.mockk.Called
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import io.mockk.verify
import io.mockk.verifyOrder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import org.junit.Test

class SetAccountSettingsUseCaseTest {

    private val accountId = DbAccountId(1)

    private val accountSettings = mockk<AccountSettings>(relaxed = true)
    private val accountSettingsFactory = mockk<AccountSettingsFactory> {
        coEvery { createOrNull(accountId) } returns accountSettings
    }
    private val automaticSyncManager = mockk<AutomaticSyncManager>(relaxed = true)
    private val syncWorkerManager = mockk<SyncWorkerManager>(relaxed = true)

    private val useCase = SetAccountSettingsUseCase(
        accountId = accountId,
        accountSettingsFactory = accountSettingsFactory,
        appScope = CoroutineScope(Dispatchers.Unconfined),
        automaticSyncManager = automaticSyncManager,
        ioDispatcher = Dispatchers.Unconfined,
        syncWorkerManager = syncWorkerManager
    )

    @Test
    fun `setCredentials() stores credentials`() = runTest {
        val credentials = Credentials(username = "user")

        useCase.setCredentials(credentials)

        verify { accountSettings.credentials(credentials) }
    }

    @Test
    fun `setContactsSyncInterval() stores interval, then updates automatic sync`() = runTest {
        useCase.setContactsSyncInterval(3600)

        verifyOrder {
            accountSettings.setSyncInterval(SyncDataType.CONTACTS, 3600)
            automaticSyncManager.updateAutomaticSync(accountId, SyncDataType.CONTACTS)
        }
    }

    @Test
    fun `setCalendarSyncInterval() stores interval, then updates automatic sync`() = runTest {
        useCase.setCalendarSyncInterval(3600)

        verifyOrder {
            accountSettings.setSyncInterval(SyncDataType.EVENTS, 3600)
            automaticSyncManager.updateAutomaticSync(accountId, SyncDataType.EVENTS)
        }
    }

    @Test
    fun `setTasksSyncInterval() stores interval, then updates automatic sync`() = runTest {
        useCase.setTasksSyncInterval(3600)

        verifyOrder {
            accountSettings.setSyncInterval(SyncDataType.TASKS, 3600)
            automaticSyncManager.updateAutomaticSync(accountId, SyncDataType.TASKS)
        }
    }

    @Test
    fun `setTasksSyncInterval() with -1 stores manual sync, then updates automatic sync`() = runTest {
        useCase.setTasksSyncInterval(-1)

        verifyOrder {
            accountSettings.setSyncInterval(SyncDataType.TASKS, null)
            automaticSyncManager.updateAutomaticSync(accountId, SyncDataType.TASKS)
        }
    }

    @Test
    fun `setSyncWiFiOnly() stores value, then updates automatic sync`() = runTest {
        useCase.setSyncWiFiOnly(true)

        verifyOrder {
            accountSettings.setSyncWiFiOnly(true)
            automaticSyncManager.updateAutomaticSync(accountId)
        }
    }

    @Test
    fun `setSyncWiFiOnly() is ignored when account doesn't exist anymore`() = runTest {
        coEvery { accountSettingsFactory.createOrNull(accountId) } returns null

        useCase.setSyncWiFiOnly(true)

        verify { automaticSyncManager wasNot Called }
    }

    @Test
    fun `setDefaultAlarm() stores alarm and requests re-sync of events`() = runTest {
        useCase.setDefaultAlarm(15)

        verify { accountSettings.setDefaultAlarm(15) }
        coVerify {
            syncWorkerManager.enqueueOneTime(
                accountId,
                dataType = SyncDataType.EVENTS,
                resync = ResyncType.RESYNC_ENTRIES
            )
        }
    }

    @Test
    fun `setDefaultAlarm() is ignored when account doesn't exist anymore`() = runTest {
        coEvery { accountSettingsFactory.createOrNull(accountId) } returns null

        useCase.setDefaultAlarm(15)

        verify { syncWorkerManager wasNot Called }
    }

}
