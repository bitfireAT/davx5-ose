/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.sync.account

import android.content.Context
import androidx.annotation.VisibleForTesting
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import at.bitfire.davdroid.accounts.check.AccountProblemDetector
import at.bitfire.davdroid.db.AppDatabase
import at.bitfire.davdroid.di.qualifier.IoDispatcher
import at.bitfire.davdroid.repository.AccountRepository
import at.bitfire.davdroid.resource.local.AddressBookAccountManager
import at.bitfire.davdroid.ui.NotificationRegistry
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.time.Duration
import java.util.concurrent.Semaphore
import java.util.logging.Logger

@HiltWorker
class AccountsCleanupWorker @AssistedInject constructor(
    @Assisted val context: Context,
    @Assisted workerParameters: WorkerParameters,
    private val accountRepository: AccountRepository,
    private val accountProblemDetector: AccountProblemDetector,
    private val addressBookAccountManager: AddressBookAccountManager,
    private val db: AppDatabase,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
    private val logger: Logger,
    private val notificationRegistry: NotificationRegistry
): CoroutineWorker(context, workerParameters) {

    @AssistedFactory
    @VisibleForTesting
    interface Factory {
        fun create(appContext: Context, workerParams: WorkerParameters): AccountsCleanupWorker
    }

    override suspend fun doWork(): Result {
        // Use IO dispatcher because lockAccountsCleanup() is blocking
        return withContext(ioDispatcher) {
            lockAccountsCleanup()
            try {
                cleanUpServices()
                cleanUpAddressBooks()
            } finally {
                unlockAccountsCleanup()
            }

            notifyAboutAccountProblems()

            Result.success()
        }
    }

    /**
     * Deletes services in the database which are not associated to a valid account.
     */
    @VisibleForTesting
    internal suspend fun cleanUpServices() {
        // Delete orphaned services in DB – only necessary as long as accounts are implemented as system accounts
        // (LegacyAccount, not in DB)
        val accountIds = accountRepository.getAll()
        logger.info("Cleaning up accounts. Currently existing accounts: ${accountIds.joinToString()}")
        val serviceDao = db.serviceDao()
        if (accountIds.isEmpty()) {
            serviceDao.deleteAll()
        } else {
            val accountNames = accountIds.map { accountId -> accountRepository.getAccountName(accountId) }
            serviceDao.deleteExceptAccounts(accountNames)
        }
    }

    /**
     * Deletes address book accounts which are not assigned to a valid account.
     */
    @VisibleForTesting
    internal suspend fun cleanUpAddressBooks() {
        val accountIds = accountRepository.getAll().toSet()

        // Use IO dispatcher because AddressBookAccountManager calls are blocking
        withContext(ioDispatcher) {
            for (addressBookAccount in addressBookAccountManager.getAll()) {
                val accountId = addressBookAccountManager.getAppAccount(addressBookAccount)
                if (accountId !in accountIds) {
                    // If no valid account exists for this address book, we can delete it
                    logger.info("Deleting address book account without valid account: $addressBookAccount")
                    addressBookAccountManager.delete(addressBookAccount)
                }
            }
        }
    }


    /**
     * Shows a notification when there are account problems, as orphaned Android accounts are not cleaned up automatically.
     * Removes it when there are no problems (anymore).
     */
    @VisibleForTesting
    internal suspend fun notifyAboutAccountProblems() {
        if (accountProblemDetector.accountWithProblemExists())
            notificationRegistry.notifyAccountsCheck()
        else
            notificationRegistry.cancelAccountsCheck()
    }


    companion object {

        const val NAME = "accounts-cleanup"

        private val mutex = Semaphore(1)
        /**
         * Prevents account cleanup from being run until `unlockAccountsCleanup` is called.
         * Can only be active once at the same time globally (blocking).
         */
        fun lockAccountsCleanup() = mutex.acquire()
        /** Must be called exactly one time after calling `lockAccountsCleanup`. */
        fun unlockAccountsCleanup() = mutex.release()

        /**
         * Enqueues [AccountsCleanupWorker] to be run once as soon as possible.
         */
        fun enqueue(context: Context) {
            // run once
            val rq = OneTimeWorkRequestBuilder<AccountsCleanupWorker>()
            WorkManager.getInstance(context).enqueue(rq.build())
        }

        /**
         * Enqueues [AccountsCleanupWorker] to be run regularly (but not necessarily now).
         *
         * Non-blocking ([WorkManager.enqueueUniquePeriodicWork]).
         */
        fun enable(context: Context) {
            // run every day
            val rq = PeriodicWorkRequestBuilder<AccountsCleanupWorker>(Duration.ofDays(1))
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(NAME, ExistingPeriodicWorkPolicy.UPDATE, rq.build())
        }

    }

}