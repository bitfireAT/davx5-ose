/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.accounts.check

import android.accounts.Account
import at.bitfire.davdroid.accounts.AndroidAccountManager
import at.bitfire.davdroid.repository.DbAccountRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import javax.inject.Inject

class DefaultAccountStatusProvider @Inject internal constructor(
    private val androidAccountManager: AndroidAccountManager,
    private val dbAccountRepository: DbAccountRepository,
) : AccountStatusProvider {

    override fun getAccountStatusFlow(): Flow<Map<Account, AccountStatus>> {
        return combine(
            androidAccountManager.getAllFlow(),
            dbAccountRepository.getAllDbAccountsFlow()  // only to check again when DB accounts change
        ) { androidAccounts, _ ->
            androidAccounts.associate { androidAccountInfo ->
                val account = androidAccountInfo.account
                val status = when {
                    androidAccountInfo.isLegacy -> AccountStatus.Legacy
                    androidAccountManager.isOrphaned(account) -> AccountStatus.Orphaned
                    else -> AccountStatus.Linked
                }

                account to status
            }
        }
    }
}
