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
import at.bitfire.davdroid.ui.accountscheck.AccountsCheckContract.AccountStatus
import at.bitfire.davdroid.ui.accountscheck.AccountsCheckContract.UseCase
import com.davx5.feature.featureflags.api.FeatureFlags
import com.davx5.feature.featureflags.api.FeatureFlagsProvider
import com.davx5.feature.featureflags.migratelegacyaccounts.api.MigrateLegacyAccounts
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import javax.inject.Inject
import at.bitfire.davdroid.accounts.check.AccountStatus as UiAccountStatus

/**
 * Gets the sorted statuses of all DAVx⁵ Android accounts, updated live.
 */
class GetAccountStatusesUseCase @Inject internal constructor(
    private val accountStatusProvider: AccountStatusProvider,
    private val featureFlagsProvider: FeatureFlagsProvider,
    private val notificationRegistry: NotificationRegistry,
) : UseCase.GetAccountStatuses {

    override operator fun invoke(): Flow<List<AccountStatus>> {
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
    }

    private fun mapToUiAccountStatuses(accountStatuses: Map<Account, UiAccountStatus>): List<AccountStatus> {
        val isMigrationAllowed = featureFlagsProvider.getFeatureFlag(FeatureFlags.MigrateLegacyAccounts).isEnabled
        return accountStatuses.map { [account, status] ->
            mapToUiAccountStatus(account, status, isMigrationAllowed)
        }
    }

    private fun mapToUiAccountStatus(
        account: Account,
        status: UiAccountStatus,
        isMigrationAllowed: Boolean
    ): AccountStatus {
        val accountName = account.name
        return when (status) {
            Linked -> AccountStatus.Linked(accountName)
            Orphaned -> AccountStatus.MissingDbAccount(account)
            Legacy -> AccountStatus.Legacy(account, isMigrationAllowed)
        }
    }

    private fun updateAccountsCheckNotification(statuses: List<AccountStatus>) {
        // for instance after the user has deleted the orphaned account
        if (statuses.none { it.isProblem }) {
            notificationRegistry.cancelAccountsCheck()
        }
    }
}
