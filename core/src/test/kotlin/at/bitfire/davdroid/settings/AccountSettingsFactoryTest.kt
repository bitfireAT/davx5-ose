/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.settings

import at.bitfire.davdroid.accounts.DbAccountId
import io.kotest.matchers.types.shouldBeSameInstanceAs
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import org.junit.Test

class AccountSettingsFactoryTest {

    private val accountId = DbAccountId(1)

    private val accountSettings = mockk<AccountSettings>()
    private val dbStore = mockk<DbAccountSettingsStore>()
    private val factory = AccountSettingsFactory(
        accountSettingsFactory = mockk {
            every { create(accountId, false, dbStore) } returns accountSettings
        },
        accountManagerSettingsStoreFactory = mockk(),
        dbAccountSettingsStoreFactory = mockk {
            every { create(accountId) } returns dbStore
        },
        ioDispatcher = Dispatchers.Unconfined
    )

    @Test
    fun `create() creates account settings`() = runTest {
        val result = factory.create(accountId)

        result shouldBeSameInstanceAs accountSettings
    }

}
