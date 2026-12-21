/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.settings

import androidx.annotation.WorkerThread
import at.bitfire.davdroid.accounts.AccountId
import at.bitfire.davdroid.accounts.DbAccountId
import at.bitfire.davdroid.accounts.LegacyAccount
import at.bitfire.davdroid.di.qualifier.IoDispatcher
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import javax.inject.Inject

class AccountSettingsFactory @Inject constructor(
    private val accountSettingsFactory: AccountSettings.Factory,
    private val accountManagerSettingsStoreFactory: AccountManagerSettingsStore.Factory,
    private val dbAccountSettingsStoreFactory: DbAccountSettingsStore.Factory,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher
) {

    /**
     * Creates the [AccountSettings] of an account on the I/O dispatcher.
     *
     * @param accountId                 account to create the settings for
     * @param abortOnMissingMigration   whether to throw an [IllegalArgumentException] when a migration is missing
     *
     * @return settings of the account
     *
     * @throws at.bitfire.davdroid.sync.account.InvalidAccountException when the account doesn't exist (anymore)
     */
    suspend fun create(accountId: AccountId, abortOnMissingMigration: Boolean = false): AccountSettings =
        withContext(ioDispatcher) {
            createBlocking(accountId, abortOnMissingMigration)
        }

    /**
     * Blocking variant of [create]. **Must only be called on a worker thread.**
     *
     * Only for legacy callers that can't suspend yet. Will be dropped during the migration to Room 3.x
     * (https://github.com/bitfireAT/davx5-ose/issues/3151).
     */
    @WorkerThread
    fun createBlocking(accountId: AccountId, abortOnMissingMigration: Boolean = false): AccountSettings {
        val store = when (accountId) {
            is LegacyAccount -> accountManagerSettingsStoreFactory.create(accountId.androidAccount)
            is DbAccountId -> dbAccountSettingsStoreFactory.create(accountId)
        }
        return accountSettingsFactory.create(accountId, abortOnMissingMigration, store).also {
            it.initialize()
        }
    }

}
