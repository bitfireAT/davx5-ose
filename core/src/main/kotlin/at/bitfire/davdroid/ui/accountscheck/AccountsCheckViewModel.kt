/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.ui.accountscheck

import android.accounts.Account
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import at.bitfire.davdroid.ui.accountscheck.AccountsCheckContract.DeleteAccountDialog
import at.bitfire.davdroid.ui.accountscheck.AccountsCheckContract.Event
import at.bitfire.davdroid.ui.accountscheck.AccountsCheckContract.UiState
import at.bitfire.davdroid.ui.accountscheck.AccountsCheckContract.UseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class AccountsCheckViewModel @Inject internal constructor(
    private val deleteAndroidAccount: UseCase.DeleteAndroidAccount,
    getAccountStatuses: UseCase.GetAccountStatuses,
    private val migrateLegacyAccount: UseCase.MigrateLegacyAccount,
): ViewModel() {

    private var deleteAccountDialogFlow = MutableStateFlow<DeleteAccountDialog?>(null)

    val uiState: StateFlow<UiState> = getAccountStatuses()
        .combine(deleteAccountDialogFlow) { accountStatuses, deleteAccountDialog ->
            UiState.Content(accountStatuses, deleteAccountDialog)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UiState.Loading)

    fun event(event: Event) {
        when (event) {
            is Event.MigrateLegacyAccountClicked -> migrateAccount(event.account)
            is Event.DeleteAccountClicked -> showDeleteAccountDialog(event.account)
            is Event.DeleteAccountConfirmed -> deleteAccount(event.account)
            is Event.DeleteAccountDialogDismissed -> dismissDeleteAccountDialog()
        }
    }

    private fun migrateAccount(account: Account) {
        viewModelScope.launch {
            migrateLegacyAccount(account)
        }
    }

    private fun showDeleteAccountDialog(account: Account) {
        deleteAccountDialogFlow.value = DeleteAccountDialog(account, account.name)
    }

    private fun dismissDeleteAccountDialog() {
        deleteAccountDialogFlow.value = null
    }

    /** Deletes the given (orphaned) Android account. [uiState] updates automatically. */
    private fun deleteAccount(account: Account) {
        viewModelScope.launch {
            dismissDeleteAccountDialog()
            deleteAndroidAccount(account)
        }
    }

}
