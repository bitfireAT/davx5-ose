/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.accounts

import android.accounts.Account
import android.accounts.AccountManager
import android.accounts.OnAccountsUpdateListener
import android.content.Context
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.annotation.WorkerThread
import at.bitfire.davdroid.R
import at.bitfire.davdroid.db.AppDatabase
import at.bitfire.davdroid.di.qualifier.IoDispatcher
import at.bitfire.davdroid.sync.account.AccountOperationFailedException
import at.bitfire.davdroid.sync.account.InvalidAccountException
import at.bitfire.synctools.util.SensitiveString
import at.bitfire.synctools.util.SensitiveString.Companion.toSensitiveString
import at.bitfire.synctools.util.setAndVerifyUserData
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.util.logging.Level
import java.util.logging.Logger
import javax.inject.Inject
import javax.inject.Provider

/**
 * Creates, looks up and observes the Android [Account]s of DAVx⁵ main accounts.
 */
class AndroidAccountManager @Inject constructor(
    private val accountManager: Provider<AccountManager>,
    @ApplicationContext context: Context,
    database: AppDatabase,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
    private val logger: Logger
) {
    private val dbAccountType = context.getString(R.string.account_type_db)
    private val legacyAccountType = context.getString(R.string.account_type)

    private val dbAccountDao = database.dbAccountDao()

    /**
     * Creates an Android account and makes sure the user data are set correctly.
     *
     * @return whether the account has been created; `false` also when Android denies creation with a [SecurityException]
     */
    fun createAccount(
        account: Account,
        userData: Map<String, String> = emptyMap(),
        password: SensitiveString? = null
    ): Boolean {
        val userDataBundle = Bundle(userData.size).apply {
            for ((key, value) in userData)
                putString(key, value)
        }

        val manager = accountManager.get()
        val created = try {
            manager.addAccountExplicitly(account, password?.asString(), userDataBundle)
        } catch (e: SecurityException) {
            logger.log(Level.WARNING, "Account creation denied", e)
            try {
                val providers = manager.authenticatorTypes
                    .filter { it.type == account.type }
                    .map { it.packageName }
                logger.warning(
                    "Registered account providers: ${
                        providers.joinToString()
                            .ifEmpty { "unknown (none visible)" }
                    }"
                )
            } catch (e: RuntimeException) {
                // getAuthenticatorTypes() rethrows RemoteException as RuntimeException
                logger.log(Level.WARNING, "Registered account providers unavailable", e)
            }
            return false
        }
        if (!created)
            return false

        // Android seems to lose the initial user data sometimes, so make sure that the values are set
        for ((key, value) in userData)
            manager.setAndVerifyUserData(account, key, value)

        return true
    }

    /**
     * Creates an Android account that is linked to the DB account via [systemAccountId].
     *
     * @return the created account, or `null` if it couldn't be created (for instance because the name is taken
     *   or there's already an account linked via [systemAccountId])
     */
    fun createLinkedAccount(name: String, systemAccountId: String): Account? {
        if (findLinkedAccount(systemAccountId) != null)
            return null

        val account = Account(name, dbAccountType)
        return account.takeIf {
            createAccount(account, mapOf(USER_DATA_SYSTEM_ACCOUNT_ID to systemAccountId))
        }
    }

    /**
     * Returns the Android account (for DB accounts) with the given [name], regardless of whether it's linked.
     */
    fun findAccountByName(name: String): Account? =
        accountManager.get().getAccountsByType(dbAccountType).firstOrNull { it.name == name }

    /**
     * Returns the Android account that is linked to the DB account via [systemAccountId].
     */
    fun findLinkedAccount(systemAccountId: String): Account? =
        accountManager.get().getAccountsByType(dbAccountType).firstOrNull { getSystemAccountId(it) == systemAccountId }

    /**
     * Returns the system account ID of [account], or `null` if it's not linked.
     */
    fun getSystemAccountId(account: Account): String? =
        accountManager.get().getUserData(account, USER_DATA_SYSTEM_ACCOUNT_ID)

    /**
     * Sets the system account ID of [account].
     */
    fun setSystemAccountId(account: Account, systemAccountId: String) =
        accountManager.get().setAndVerifyUserData(account, USER_DATA_SYSTEM_ACCOUNT_ID, systemAccountId)

    /**
     * Gets all the given [keys] from [account]'s user data.
     * Non-present or `null` keys are not included in the result, so keys of the returned map may not include all [keys].
     */
    fun getUserData(account: Account, keys: Set<String>): Map<String, String> {
        val accountManager = accountManager.get()
        return keys.mapNotNull { key -> accountManager.getUserData(account, key)?.let { key to it } }
            .toMap()
    }

    /**
     * Sets all the values in [data] as user data for [account].
     *
     * This function is a temporary addition until we get rid of legacy accounts. User data should be manipulated by
     * specific functions (such as [setSystemAccountId]) instead of broadly modifying it.
     */
    @Deprecated("User data should not be manipulated directly")
    fun setUserData(account: Account, data: Map<String, String>) {
        val accountManager = accountManager.get()
        for ((key, value) in data) {
            accountManager.setAndVerifyUserData(account, key, value)
        }
    }

    /**
     * Checks whether the given Android account is orphaned, i.e. not linked to an existing DB account.
     */
    suspend fun isOrphaned(account: Account): Boolean {
        val systemAccountId = getSystemAccountId(account)
        return systemAccountId == null || dbAccountDao.getFromSystemAccountId(systemAccountId) == null
    }

    fun isOrphanedBlocking(account: Account): Boolean {
        val systemAccountId = getSystemAccountId(account)
        return systemAccountId == null || dbAccountDao.getFromSystemAccountIdBlocking(systemAccountId) == null
    }

    /**
     * Removes the given Android account.
     */
    fun removeAccount(account: Account) {
        logger.info("Removing Android account $account")
        accountManager.get().removeAccountExplicitly(account)
    }

    /**
     * Removes the Android account associated with the given app account.
     */
    fun removeAccount(accountId: AccountId) {
        val androidAccount = getAndroidAccount(accountId)
        if (androidAccount != null) {
            removeAccount(androidAccount)
        }
    }

    /**
     * Returns the Android [Account] for a given [AccountId].
     *
     * For DB accounts, this is the linked Android account, which is only created on demand by [AndroidAccountProvider].
     *
     * @return the Android account for the given [accountId], or `null` if the DB account or its linked Android
     *   account doesn't exist
     */
    @WorkerThread
    fun getAndroidAccount(accountId: AccountId): Account? =
        when (accountId) {
            is LegacyAccount -> accountId.androidAccount
            is DbAccountId -> {
                val dbAccount = dbAccountDao.getBlocking(accountId.id)
                if (dbAccount != null)
                    findLinkedAccount(dbAccount.systemAccountId)
                else
                    null
            }
        }

    /**
     * Like [getAndroidAccount], but throws if there's no Android account.
     *
     * @return the Android account for the given [accountId]
     * @throws InvalidAccountException if the DB account or its linked Android account doesn't exist
     */
    @WorkerThread
    fun getAndroidAccountOrThrow(accountId: AccountId): Account =
        getAndroidAccount(accountId) ?: throw InvalidAccountException(accountId)

    /**
     * Returns a flow that updates automatically whenever the account with id [accountId] is updated.
     * @param accountId The id of the account to get updates from
     * @param handler The handler to attach the listener to
     */
    fun getAndroidAccountFlow(
        accountId: AccountId,
        handler: Handler = Handler(Looper.getMainLooper())
    ): Flow<Account?> = callbackFlow {
        val accountManager = accountManager.get()

        // The listener runs on [handler] (main thread by default), so it must not access the database.
        // It only forwards the accounts; they're processed below in the io dispatcher.
        val listener = OnAccountsUpdateListener { accounts ->
            trySend(accounts.toList())
        }
        accountManager.addOnAccountsUpdatedListener(listener, handler, true)

        awaitClose {
            accountManager.removeOnAccountsUpdatedListener(listener)
        }
    }.map { accounts ->
        val account = getAndroidAccount(accountId) ?: return@map null
        // It's still possible that the account doesn't exist anymore; the list given by the account manager is authoritative
        account.takeIf { accounts.contains(it) }
    }.flowOn(ioDispatcher) // we access the database, so run the mapping in the io dispatcher

    /**
     * Observes the Android accounts of legacy accounts and DB accounts, without address book accounts.
     *
     * @return flow that emits again when Android accounts are added, removed or renamed
     */
    fun getAllFlow(): Flow<List<AndroidAccountInfo>> = callbackFlow {
        val accountManager = accountManager.get()

        // The listener runs on the main thread, so it only forwards the accounts.
        val listener = OnAccountsUpdateListener { accounts ->
            trySend(accounts.filter { it.type == legacyAccountType || it.type == dbAccountType })
        }
        accountManager.addOnAccountsUpdatedListener(listener, null, true)

        awaitClose {
            accountManager.removeOnAccountsUpdatedListener(listener)
        }
    }.conflate()    // only the latest account list is relevant
        .map { accounts ->
            accounts.map { account ->
                AndroidAccountInfo(account, isLegacy = account.type == legacyAccountType)
            }
        }
        .distinctUntilChanged()     // after mapping, because a removed and re-created account with the same name can have another linked ID
        .flowOn(ioDispatcher)     // registering the listener and reading user data cause I/O

    @WorkerThread
    fun getAll(): List<AndroidAccountInfo> {
        val accountManager = accountManager.get()
        return buildList {
            for (account in accountManager.getAccountsByType(legacyAccountType)) {
                add(AndroidAccountInfo(account, isLegacy = true))
            }
            for (account in accountManager.getAccountsByType(dbAccountType)) {
                add(AndroidAccountInfo(account, isLegacy = false))
            }
        }
    }

    /**
     * Returns the [AccountId] for a given Android [Account].
     *
     * @return the [DbAccountId] of the linked DB account, or a [LegacyAccount] for legacy accounts.
     *   `null` if [account] is not linked to an existing DB account (orphaned).
     */
    suspend fun getAccountId(account: Account): AccountId? {
        if (account.type != dbAccountType)
            return LegacyAccount(account)

        val systemAccountId = withContext(ioDispatcher) { getSystemAccountId(account) } ?: return null
        return dbAccountDao.getFromSystemAccountId(systemAccountId)?.let { DbAccountId(it.id) }
    }

    /**
     * Make sure a DAVx⁵ Android account is visible to a given third-party app (jtx board, tasks app).
     *
     * @param systemAccount system account
     * @param packageName   package name of the app that must see the account
     */
    fun ensureAccountVisibility(systemAccount: Account, packageName: String) {
        if (Build.VERSION.SDK_INT >= 26) {
            // Warning: If setAccountVisibility is called, Android 12 broadcasts the
            // AccountManager.LOGIN_ACCOUNTS_CHANGED_ACTION Intent. This cancels running syncs and starts them again!
            // So make sure setAccountVisibility is only called when necessary.
            val accountManager = accountManager.get()

            if (accountManager.getAccountVisibility(systemAccount, packageName) != AccountManager.VISIBILITY_VISIBLE) {
                accountManager.setAccountVisibility(systemAccount, packageName, AccountManager.VISIBILITY_VISIBLE)
            }
        }
    }

    /**
     * Renames an account by adding the new one, copying its data, and removing the old one.
     *
     * **Important:** User data is not copied over to the new account. It's responsibility of the caller to copy it in [onUpdate].
     *
     * @param oldAccount The account to rename.
     * @param newName The new name to set to the account.
     * @param onUpdate Called before removing the old account. You may perform any extra copying operations between the
     * accounts here, before the old one is gone.
     */
    suspend fun renameWithData(
        oldAccount: Account,
        newName: String,
        onUpdate: suspend (newAccount: Account) -> Unit
    ): Account = withContext(ioDispatcher + NonCancellable) {
        require(newName.isNotBlank()) { "New account name must not be blank." }

        if (oldAccount.name == newName) {
            // Names already match, no need to rename
            return@withContext oldAccount
        }

        val accountManager = accountManager.get()

        // First, check if the account already exists
        val existingAccount = accountManager.getAccountsByType(oldAccount.type).find { it.name == newName }
        if (existingAccount != null) {
            // An account already exists with the desired name
            throw IllegalStateException("An account already exists with name \"$newName\"")
        }

        val newAccount = Account(newName, oldAccount.type)

        // First, to create the new account, fetch the data from the old account
        val oldPassword: String? = accountManager.getPassword(oldAccount)
        if (!createAccount(newAccount, password = oldPassword?.toSensitiveString())) {
            throw AccountOperationFailedException("New account could not be created.")
        }

        try {
            // onUpdate is now called, so that the caller can do all the movements required through the accounts
            onUpdate(newAccount)
        } catch (e: Exception) {
            // onUpdate failed, rollback
            if (!accountManager.removeAccountExplicitly(newAccount)) {
                throw AccountOperationFailedException("Could not remove account after failure on onUpdate.", e)
            }
            throw e
        }

        // When done, delete the old account
        if (!accountManager.removeAccountExplicitly(oldAccount)) {
            throw AccountOperationFailedException("Old account could not be deleted.")
        }

        newAccount
    }

    companion object {

        /** User data key of Android accounts that references the linked DB account via system account ID */
        const val USER_DATA_SYSTEM_ACCOUNT_ID = "system_account_id"

    }

}
