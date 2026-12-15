/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.ui.accountscheck

import android.accounts.Account
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import at.bitfire.davdroid.accounts.AndroidAccountManager
import at.bitfire.davdroid.di.qualifier.IoDispatcher
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class AccountsCheckViewModel @Inject internal constructor(
    private val androidAccountManager: AndroidAccountManager,
    getAccountStatuses: AccountStatusesUseCase,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
): ViewModel() {

    val accounts: StateFlow<List<AccountStatus>?> = getAccountStatuses(viewModelScope)

    /** Deletes the given (orphaned) Android account. [accounts] updates automatically. */
    fun deleteAndroidAccount(account: Account) {
        viewModelScope.launch(ioDispatcher) {
            androidAccountManager.removeAccount(account)
        }
    }

}
