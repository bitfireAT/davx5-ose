/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.ui.accountscheck

import android.accounts.Account
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import at.bitfire.davdroid.accounts.AndroidAccountManager
import at.bitfire.davdroid.di.qualifier.IoDispatcher
import at.bitfire.davdroid.ui.accountscheck.AccountsCheckContract.UiState
import at.bitfire.davdroid.ui.accountscheck.AccountsCheckContract.UseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class AccountsCheckViewModel @Inject internal constructor(
    private val deleteAndroidAccount: UseCase.DeleteAndroidAccount,
    getAccountStatuses: UseCase.GetAccountStatuses,
): ViewModel() {

    val uiState: StateFlow<UiState> = getAccountStatuses()
        .map { UiState.Content(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UiState.Loading)


    /** Deletes the given (orphaned) Android account. [uiState] updates automatically. */
    fun deleteAndroidAccount(account: Account) {
        viewModelScope.launch {
            deleteAndroidAccount.invoke(account)
        }
    }

}
