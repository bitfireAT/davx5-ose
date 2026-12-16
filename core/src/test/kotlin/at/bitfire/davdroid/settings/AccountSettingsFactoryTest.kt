/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.settings

import at.bitfire.davdroid.accounts.DbAccountId
import at.bitfire.davdroid.sync.account.InvalidAccountException
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.types.shouldBeSameInstanceAs
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import io.mockk.verify
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import org.junit.Test

class AccountSettingsFactoryTest {

    private val accountId = DbAccountId(1)

    private val accountSettings = mockk<AccountSettings> {
        every { initialize() } just runs
    }
    private val dbStore = mockk<DbAccountSettingsStore>()
    private val factory = AccountSettingsFactory(
        accountSettingsFactory = mockk {
            every { create(accountId, false, dbStore) } returns accountSettings
        },
        accountManagerSettingsStoreFactory = mockk(),
        dbAccountSettingsStoreFactory = mockk {
            every { create(accountId) } returns dbStore
        },
        ioDispatcher = Dispatchers.Unconfined,
        logger = mockk(relaxed = true)
    )

    @Test
    fun `create() returns initialized account settings`() = runTest {
        val result = factory.create(accountId)

        result shouldBeSameInstanceAs accountSettings
        verify(exactly = 1) { accountSettings.initialize() }
    }

    @Test
    fun `createOrNull() returns null when account doesn't exist`() = runTest {
        every { accountSettings.initialize() } throws InvalidAccountException(accountId)

        val result = factory.createOrNull(accountId)

        result.shouldBeNull()
    }

    @Test
    fun `createBlocking() returns initialized account settings`() {
        val result = factory.createBlocking(accountId)

        result shouldBeSameInstanceAs accountSettings
        verify(exactly = 1) { accountSettings.initialize() }
    }

}
