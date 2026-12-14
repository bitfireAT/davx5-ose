/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.ui.accountscheck

import android.accounts.Account
import at.bitfire.davdroid.accounts.AndroidAccountManager
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class AccountsCheckViewModelTest {

    private val accountStatusesUseCase = mockk<AccountStatusesUseCase>().also {
        every { it.invoke(any()) } returns MutableStateFlow(emptyList())
    }

    private val androidAccountManager = mockk<AndroidAccountManager> {
        every { removeAccount(any<Account>()) } returns Unit
    }

    private val orphan = Account("Orphan", "db")

    @Test
    fun `deleteAndroidAccount() removes Android account`() = runTest {
        val testDispatcher = StandardTestDispatcher()
        val viewModel = AccountsCheckViewModel(
            androidAccountManager = androidAccountManager,
            getAccountStatuses = accountStatusesUseCase,
            ioDispatcher = testDispatcher,
        )

        viewModel.deleteAndroidAccount(orphan)

        testDispatcher.scheduler.advanceUntilIdle()
        verify { androidAccountManager.removeAccount(orphan) }
    }
}
