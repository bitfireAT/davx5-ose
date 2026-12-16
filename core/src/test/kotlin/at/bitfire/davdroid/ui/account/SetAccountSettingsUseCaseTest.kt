/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.ui.account

import at.bitfire.davdroid.accounts.DbAccountId
import at.bitfire.davdroid.settings.AccountSettings
import at.bitfire.davdroid.settings.AccountSettingsFactory
import at.bitfire.davdroid.settings.Credentials
import at.bitfire.davdroid.sync.ResyncType
import at.bitfire.davdroid.sync.SyncDataType
import at.bitfire.davdroid.sync.account.InvalidAccountException
import at.bitfire.davdroid.sync.worker.SyncWorkerManager
import io.mockk.Called
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import org.junit.Test

class SetAccountSettingsUseCaseTest {

    private val accountId = DbAccountId(1)

    private val accountSettings = mockk<AccountSettings>(relaxed = true)
    private val accountSettingsFactory = mockk<AccountSettingsFactory> {
        coEvery { create(accountId) } returns accountSettings
    }
    private val syncWorkerManager = mockk<SyncWorkerManager>(relaxed = true)

    private val useCase = SetAccountSettingsUseCase(
        accountId = accountId,
        accountSettingsFactory = accountSettingsFactory,
        appScope = CoroutineScope(Dispatchers.Unconfined),
        ioDispatcher = Dispatchers.Unconfined,
        logger = mockk(relaxed = true),
        syncWorkerManager = syncWorkerManager
    )

    @Test
    fun `setCredentials() stores credentials`() = runTest {
        val credentials = Credentials(username = "user")

        useCase.setCredentials(credentials)

        verify { accountSettings.credentials(credentials) }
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
        coEvery { accountSettingsFactory.create(accountId) } throws InvalidAccountException(accountId)

        useCase.setDefaultAlarm(15)

        verify { syncWorkerManager wasNot Called }
    }

}
