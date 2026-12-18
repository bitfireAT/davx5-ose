/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.ui.accountscheck

import android.accounts.Account
import at.bitfire.davdroid.accounts.AndroidAccountManager
import at.bitfire.davdroid.di.qualifier.IoDispatcher
import at.bitfire.davdroid.ui.accountscheck.AccountsCheckContract.UseCase
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import javax.inject.Inject

class DeleteAndroidAccountUseCase @Inject constructor(
    private val androidAccountManager: AndroidAccountManager,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : UseCase.DeleteAndroidAccount {

    override suspend fun invoke(account: Account) {
        withContext(ioDispatcher) {
            androidAccountManager.removeAccount(account)
        }
    }
}
