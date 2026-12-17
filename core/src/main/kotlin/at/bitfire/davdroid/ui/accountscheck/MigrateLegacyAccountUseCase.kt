/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.ui.accountscheck

import android.accounts.Account
import at.bitfire.davdroid.accounts.LegacyAccountMigration
import at.bitfire.davdroid.ui.accountscheck.AccountsCheckContract.UseCase
import javax.inject.Inject

class MigrateLegacyAccountUseCase @Inject constructor(
    private val legacyAccountMigration: LegacyAccountMigration,
) : UseCase.MigrateLegacyAccount {

    override suspend fun invoke(account: Account) {
        legacyAccountMigration.migrate(account)
    }
}
