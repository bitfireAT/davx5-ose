/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.ui.accountscheck

import android.accounts.Account
import app.cash.turbine.test
import at.bitfire.davdroid.ui.accountscheck.AccountsCheckContract.AccountStatus
import at.bitfire.davdroid.ui.accountscheck.AccountsCheckContract.Event
import at.bitfire.davdroid.ui.accountscheck.AccountsCheckContract.UiState
import at.bitfire.davdroid.ui.accountscheck.AccountsCheckContract.UseCase
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class AccountsCheckViewModelTest {

    private val accountStatusesFlow = MutableStateFlow<List<AccountStatus>?>(null)
    private val accountStatusesUseCase = UseCase.GetAccountStatuses { accountStatusesFlow.filterNotNull() }

    private val deleteAccountCalls = mutableListOf<Account>()
    private val deleteAndroidAccountUseCase = UseCase.DeleteAndroidAccount { account ->
        deleteAccountCalls.add(account)
    }

    private val migrateLegacyAccountUseCase = UseCase.MigrateLegacyAccount { }

    val viewModel = AccountsCheckViewModel(
        deleteAndroidAccount = deleteAndroidAccountUseCase,
        getAccountStatuses = accountStatusesUseCase,
        migrateLegacyAccount =  migrateLegacyAccountUseCase,
    )

    private val account = Account("Orphan", "db")


    @Test
    fun `uiState should be UiState_Loading until GetAccountStatuses emits`() = runTest {
        viewModel.uiState.test {
            awaitItem().shouldBe(UiState.Loading)

            accountStatusesFlow.value = emptyList()

            awaitItem().shouldBeInstanceOf<UiState.Content>().accountStatuses.shouldBeEmpty()
        }
    }

    @Test
    fun `DeleteAccountConfirmed event should remove Android account`() = runTest {
        viewModel.event(Event.DeleteAccountConfirmed(account))

        deleteAccountCalls.shouldContainExactly(account)
    }
}
