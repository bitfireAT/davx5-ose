/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.ui.accountscheck

import android.accounts.Account
import at.bitfire.davdroid.accounts.check.AccountStatus.Legacy
import at.bitfire.davdroid.accounts.check.AccountStatus.Linked
import at.bitfire.davdroid.accounts.check.AccountStatus.Orphaned
import at.bitfire.davdroid.accounts.check.AccountStatusProvider
import at.bitfire.davdroid.ui.NotificationRegistry
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject
import at.bitfire.davdroid.accounts.check.AccountStatus as UiAccountStatus

/**
 * Gets the sorted statuses of all DAVx⁵ Android accounts, updated live. `null` while loading.
 */
class AccountStatusesUseCase @Inject internal constructor(
    private val accountStatusProvider: AccountStatusProvider,
    private val notificationRegistry: NotificationRegistry,
) {

    operator fun invoke(viewModelScope: CoroutineScope): StateFlow<List<AccountStatus>?> {
        return accountStatusProvider.getAccountStatusFlow()
            .map { accountStatuses ->
                mapToUiAccountStatuses(accountStatuses)
            }
            .onEach { statuses ->
                updateAccountsCheckNotification(statuses)
            }
            .map { statuses ->
                statuses.sortedWith(
                    compareByDescending<AccountStatus> { it.isProblem }
                        .thenBy(String.CASE_INSENSITIVE_ORDER) { it.name }
                )
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    }

    private fun mapToUiAccountStatuses(accountStatuses: Map<Account, UiAccountStatus>): List<AccountStatus> =
        accountStatuses.map { (account, status) ->
            mapToUiAccountStatus(account, status)
        }

    private fun mapToUiAccountStatus(account: Account, status: UiAccountStatus): AccountStatus {
        val accountName = account.name
        return when (status) {
            Linked -> AccountStatus.Linked(accountName)
            Orphaned -> AccountStatus.MissingDbAccount(account)
            Legacy -> AccountStatus.Legacy(accountName)
        }
    }

    private fun updateAccountsCheckNotification(statuses: List<AccountStatus>) {
        // for instance after the user has deleted the orphaned account
        if (statuses.none { it.isProblem }) {
            notificationRegistry.cancelAccountsCheck()
        }
    }
}
