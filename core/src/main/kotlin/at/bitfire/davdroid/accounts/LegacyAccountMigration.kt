/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.accounts

import android.accounts.Account
import android.accounts.AccountManager
import android.content.Context
import androidx.annotation.WorkerThread
import at.bitfire.davdroid.R
import at.bitfire.davdroid.db.DbAccount
import at.bitfire.davdroid.db.DbAccountDao
import at.bitfire.davdroid.db.ServiceDao
import at.bitfire.davdroid.di.qualifier.ApplicationScope
import at.bitfire.davdroid.di.qualifier.IoDispatcher
import at.bitfire.davdroid.resource.local.LocalCalendarStore
import at.bitfire.davdroid.settings.AccountSettings
import at.bitfire.davdroid.settings.DbAccountSettingsStore
import at.bitfire.davdroid.sync.SyncFrameworkSettingsUpdater
import at.bitfire.davdroid.sync.TasksAppManager
import at.bitfire.synctools.util.SensitiveString.Companion.toSensitiveString
import at.bitfire.synctools.util.setAndVerifyUserData
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import java.util.logging.Level
import java.util.logging.Logger
import javax.inject.Inject
import kotlin.uuid.Uuid

/**
 * Converts legacy accounts into database accounts.
 */
class LegacyAccountMigration @Inject constructor(
    private val accountManager: AccountManager,
    private val androidAccountManager: AndroidAccountManager,
    @ApplicationScope private val applicationScope: CoroutineScope,
    @ApplicationContext context: Context,
    private val dbAccountDao: DbAccountDao,
    private val dbAccountSettingsStoreFactory: DbAccountSettingsStore.Factory,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
    private val localCalendarStore: LocalCalendarStore,
    private val logger: Logger,
    private val serviceDao: ServiceDao,
    private val syncFrameworkSettingsUpdater: SyncFrameworkSettingsUpdater,
    private val tasksAppManager: TasksAppManager
) {
    private val mainLegacyAccountType = context.getString(R.string.account_type)
    private val mainDbAccountType = context.getString(R.string.account_type_db)
    private val addressBookAccountType = context.getString(R.string.account_type_address_book)

    suspend fun migrate(account: Account) {
        applicationScope.launch(ioDispatcher) {
            migrateInApplicationScope(account)
        }.join()
    }

    @WorkerThread
    private suspend fun migrateInApplicationScope(oldAccount: Account) {
        val dbAccount = createDatabaseAccount(name = oldAccount.name)
        val accountId = DbAccountId(dbAccount.id)

        val newAccount = createAndroidAccount(oldAccount, systemAccountId = dbAccount.systemAccountId)

        moveContentProviderData(oldAccount, newAccount)

        updateAddressBookLinks(oldAccount, systemAccountId = dbAccount.systemAccountId)

        copyAccountSettings(oldAccount, accountId)

        updateServiceTable(oldAccount, dbAccount)

        updateSyncFrameworkSettings(accountId, newAccount)

        removeLegacyAccount(oldAccount)
    }

    private suspend fun createDatabaseAccount(name: String): DbAccount {
        val systemAccountId = Uuid.random().toHexDashString()
        val dbAccount = DbAccount(name = name, systemAccountId = systemAccountId)
        val dbId = dbAccountDao.insert(dbAccount)

        return dbAccount.copy(id = dbId)
    }

    @WorkerThread
    private fun createAndroidAccount(account: Account, systemAccountId: String): Account {
        return androidAccountManager.createLinkedAccount(account.name, systemAccountId)
            ?: error("Couldn't create Android account")
    }

    @WorkerThread
    private fun moveContentProviderData(oldAccount: Account, newAccount: Account) {
        localCalendarStore.acquireLocalStorageClient(true)?.use { client ->
            localCalendarStore.updateOwner(oldAccount, newAccount, client)
        }

        val store = tasksAppManager.getDataStore()
        store?.acquireLocalStorageClient(true)?.use { client ->
            store.updateOwner(oldAccount, newAccount, client)
        }
    }

    @WorkerThread
    private fun updateAddressBookLinks(oldAccount: Account, systemAccountId: String) {
        accountManager.getAccountsByType(addressBookAccountType)
            .asSequence()
            .filter { addressBookAccount ->
                getOwnerAccountForAddressBookAccount(addressBookAccount) == oldAccount
            }
            .forEach { addressBookAccount ->
                accountManager.setAndVerifyUserData(
                    addressBookAccount,
                    USER_DATA_SYSTEM_ACCOUNT_ID,
                    systemAccountId
                )
                accountManager.setAndVerifyUserData(addressBookAccount, USER_DATA_ACCOUNT_NAME, null)
                accountManager.setAndVerifyUserData(addressBookAccount, USER_DATA_ACCOUNT_TYPE, mainDbAccountType)
            }
    }

    @WorkerThread
    private fun getOwnerAccountForAddressBookAccount(account: Account): Account? {
        val ownerName = accountManager.getUserData(account, USER_DATA_ACCOUNT_NAME)
        val ownerType = accountManager.getUserData(account, USER_DATA_ACCOUNT_TYPE)

        return if (ownerName != null && ownerType == mainLegacyAccountType) {
            Account(ownerName, ownerType)
        } else {
            null
        }
    }

    @WorkerThread
    private fun copyAccountSettings(account: Account, dbAccountId: DbAccountId) {
        val settingsStore = dbAccountSettingsStoreFactory.create(dbAccountId)

        for (key in AccountSettingKeys) {
            val value = accountManager.getUserData(account, key)
            if (value != null) {
                settingsStore.putValue(key, value)
            }
        }

        val password = accountManager.getPassword(account)
        if (password != null) {
            settingsStore.putSensitiveValue(KEY_PASSWORD, password.toSensitiveString())
        }
    }

    private fun updateServiceTable(oldAccount: Account, dbAccount: DbAccount) {
        serviceDao.migrateLegacyAccount(name = oldAccount.name, accountId = dbAccount.id)
    }

    @WorkerThread
    private fun updateSyncFrameworkSettings(accountId: DbAccountId, account: Account) {
        try {
            syncFrameworkSettingsUpdater.update(accountId, account)
        } catch (e: Exception) {
            logger.log(Level.WARNING, "Couldn't update sync framework settings for $accountId", e)
        }
    }

    private fun removeLegacyAccount(oldAccount: Account) {
        androidAccountManager.removeAccount(oldAccount)
    }

    companion object {
        //TODO: Once legacy accounts are force-migrated, they no longer take part in the account settings migration
        // process. At this point we need to copy the data from `AccountSettings` to this class to protect against
        // future changes to `AccountSettings`.
        // The account settings copied from the legacy account will be migrated (if necessary) once the data is copied
        // to the database and an `AccountSettings` instance is created for the newly created database account.
        private val AccountSettingKeys = AccountSettings.userDataKeys
        private const val KEY_PASSWORD = AccountSettings.KEY_PASSWORD

        private const val USER_DATA_SYSTEM_ACCOUNT_ID = "system_account_id"
        private const val USER_DATA_ACCOUNT_NAME = "account_name"
        private const val USER_DATA_ACCOUNT_TYPE = "account_type"
    }
}
