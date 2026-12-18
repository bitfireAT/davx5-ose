/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.settings.migration

import android.accounts.Account
import at.bitfire.davdroid.accounts.AndroidAccountManager
import at.bitfire.davdroid.accounts.LegacyAccount
import at.bitfire.davdroid.settings.AccountSettings
import at.bitfire.davdroid.settings.AccountSettingsFactory
import at.bitfire.davdroid.settings.InMemorySettingsStore
import at.bitfire.davdroid.sync.AutomaticSyncManager
import at.bitfire.davdroid.sync.SyncDataType
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import io.mockk.verifyOrder
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class AccountSettingsMigration14Test {

    private val account = Account("test", "test")
    private val accountId = LegacyAccount(account)

    private val accountSettings = mockk<AccountSettings>(relaxed = true)
    private val automaticSyncManager = mockk<AutomaticSyncManager>(relaxed = true)

    private val migration = AccountSettingsMigration14(
        accountSettingsFactory = mockk<AccountSettingsFactory> {
            every { createBlocking(accountId) } returns accountSettings
        },
        androidAccountManager = mockk<AndroidAccountManager> {
            every { getAndroidAccountOrThrow(accountId) } returns account
        },
        automaticSyncManager = automaticSyncManager,
        logger = mockk(relaxed = true)
    )

    @Test
    fun `migrate() stores interval, then updates automatic sync`() {
        every { accountSettings.getSyncInterval(any()) } returns 3600

        migration.migrate(accountId, InMemorySettingsStore())

        verifyOrder {
            for (dataType in SyncDataType.entries) {
                accountSettings.setSyncInterval(dataType, 3600)
                automaticSyncManager.updateAutomaticSync(accountId, dataType)
            }
        }
    }

    @Test
    fun `migrate() doesn't update automatic sync of data types without interval`() {
        every { accountSettings.getSyncInterval(any()) } returns null
        every { accountSettings.getSyncInterval(SyncDataType.EVENTS) } returns 3600

        migration.migrate(accountId, InMemorySettingsStore())

        verify(exactly = 1) { automaticSyncManager.updateAutomaticSync(any(), any()) }
    }

}
