/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.sync

import android.accounts.Account
import android.provider.CalendarContract
import androidx.annotation.WorkerThread
import at.bitfire.davdroid.accounts.AccountId
import at.bitfire.davdroid.db.Service
import at.bitfire.davdroid.repository.DavServiceRepository
import at.bitfire.davdroid.resource.local.LocalAddressBookStore
import at.bitfire.davdroid.settings.AccountSettingsFactory
import at.bitfire.davdroid.sync.adapter.SyncFrameworkIntegration
import javax.inject.Inject
import javax.inject.Provider

/**
 * Updates the sync framework settings (sync-ability and content-triggered sync) of Android accounts
 * according to the account services and settings.
 *
 * This is the only part of automatic synchronization that depends on Android accounts:
 *
 * - [update] covers the main Android account and its address book accounts.
 * - [updateAddressBooks] only covers the address book accounts, which can exist without the main Android account.
 */
class SyncFrameworkSettingsUpdater @Inject constructor(
    private val accountSettingsFactory: AccountSettingsFactory,
    private val localAddressBookStore: LocalAddressBookStore,
    private val serviceRepository: DavServiceRepository,
    private val syncFramework: SyncFrameworkIntegration,
    private val tasksAppManager: Provider<TasksAppManager>
) {

    /**
     * Whether automatic synchronization is possible for the given account and data type, i.e. whether
     * there's a [Service] for it and (for tasks) a tasks app is installed.
     */
    @WorkerThread
    fun isAutomaticSyncPossible(accountId: AccountId, dataType: SyncDataType): Boolean {
        val serviceType = when (dataType) {
            SyncDataType.CONTACTS -> Service.TYPE_CARDDAV
            SyncDataType.EVENTS,
            SyncDataType.TASKS -> Service.TYPE_CALDAV
        }
        val hasService = serviceRepository.getByAccountIdAndTypeBlocking(accountId, serviceType) != null

        val hasProvider = if (dataType == SyncDataType.TASKS)
            tasksAppManager.get().currentProvider() != null
        else
            true

        return hasService && hasProvider
    }

    /**
     * Updates the sync framework settings of the main Android account and its address book accounts for all data types.
     *
     * @param accountId account whose services and settings are used
     * @param account   main Android account of [accountId]
     */
    @WorkerThread
    fun update(accountId: AccountId, account: Account) {
        for (dataType in SyncDataType.entries)
            update(accountId, account, dataType)
    }

    /**
     * Updates the sync framework settings of the main Android account for the given data type.
     * For [SyncDataType.CONTACTS], this includes the address book accounts (see [updateAddressBooks]).
     *
     * @param accountId account whose services and settings are used
     * @param account   main Android account of [accountId]
     * @param dataType  data type to update
     */
    @WorkerThread
    fun update(accountId: AccountId, account: Account, dataType: SyncDataType) {
        when (dataType) {
            SyncDataType.CONTACTS -> {
                // contacts are synchronized over the address book accounts, never over the main account
                disable(account, dataType)
                updateAddressBooks(accountId)
            }
            SyncDataType.EVENTS ->
                if (isAutomaticSyncPossible(accountId, dataType))
                    enableAuthority(accountId, account, dataType, CalendarContract.AUTHORITY)
                else
                    disable(account, dataType)
            SyncDataType.TASKS ->
                if (isAutomaticSyncPossible(accountId, dataType))
                    enableAuthority(accountId, account, dataType, tasksAppManager.get().currentProvider()?.authority)
                else
                    disable(account, dataType)
        }
    }

    /**
     * Updates the sync framework settings of all existing address book accounts, if there's a CardDAV service.
     * Doesn't touch the main Android account, which doesn't have to exist. Also called by [update] for contacts.
     *
     * @param accountId account that owns the address books
     */
    @WorkerThread
    fun updateAddressBooks(accountId: AccountId) {
        if (!isAutomaticSyncPossible(accountId, SyncDataType.CONTACTS))
            return

        localAddressBookStore.acquireLocalStorageClient()?.use { client ->
            for (addressBookAccount in localAddressBookStore.getAll(accountId, client))
                addressBookAccount.updateSyncFrameworkSettings()
        }
    }

    private fun disable(account: Account, dataType: SyncDataType) {
        for (authority in dataType.possibleAuthorities()) {
            syncFramework.disableSyncAbility(account, authority)
            // no need to disable content-triggered sync, as it can't be active when sync-ability is disabled
        }
    }

    private fun enableAuthority(accountId: AccountId, account: Account, dataType: SyncDataType, authority: String?) {
        val syncInterval = accountSettingsFactory.createBlocking(accountId).getSyncInterval(dataType)
        val possibleAuthorities = dataType.possibleAuthorities()
        if (authority != null && syncInterval != null) {
            // enable given authority, but completely disable all other possible authorities
            // (for instance, tasks apps which are not the current task app)
            syncFramework.enableSyncOnContentChange(account, authority)
            for (disableAuthority in possibleAuthorities - authority)
                syncFramework.disableSyncAbility(account, disableAuthority)
        } else
            for (authority in possibleAuthorities)
                syncFramework.disableSyncOnContentChange(account, authority)
    }

}
