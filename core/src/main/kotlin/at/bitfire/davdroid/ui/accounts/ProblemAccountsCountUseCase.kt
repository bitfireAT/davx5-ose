/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.ui.accounts

import at.bitfire.davdroid.accounts.check.DefaultAccountStatusProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/**
 * Gets the number of accounts with a problem in the "Android accounts" view
 */
class ProblemAccountsCountUseCase @Inject constructor(
    private val accountStatusProvider: DefaultAccountStatusProvider,
) {
    operator fun invoke(viewModelScope: CoroutineScope): StateFlow<Int> {
        return accountStatusProvider.getAccountStatusFlow()
            .map { accountStatusMap ->
                accountStatusMap.count { (_, status) -> status.isProblem }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)
    }
}
