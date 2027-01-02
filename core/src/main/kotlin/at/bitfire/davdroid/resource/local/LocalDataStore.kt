/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.resource.local

import android.accounts.Account
import androidx.annotation.WorkerThread
import at.bitfire.davdroid.accounts.AccountId
import at.bitfire.davdroid.db.Collection
import at.bitfire.davdroid.settings.AccountSettings
import at.bitfire.synctools.storage.LocalStorageClient
import javax.annotation.WillNotClose

/**
 * Represents a local data store for a specific collection type.
 * Manages creation, update, and deletion of collections of the given type.
 *
 * @param CollectionT   type of the local collections
 * @param OwnerT        account type that owns the local collections (defined by the sub-interfaces)
 */
sealed interface LocalDataStore<CollectionT: LocalCollection<*>, OwnerT: Any> {

    /**
     * Content provider authority for the data store.
     */
    val authority: String

    /**
     * Acquires a [LocalStorageClient] for the data store. The result of this call should be passed to all other
     * methods of this class.
     *
     * **The caller is responsible for closing the `LocalStorageClient`!**
     *
     * @param throwOnMissingPermissions If `true`, the function will throw [SecurityException] if permissions are not
     *   granted.
     *
     * @return the `LocalStorageClient`, or `null` if the underlying content provider could not be acquired (or
     *   permissions are not granted and [throwOnMissingPermissions] is `false`)
     *
     * @throws SecurityException on missing permissions
     */
    fun acquireLocalStorageClient(throwOnMissingPermissions: Boolean = false): LocalStorageClient?

    /**
     * Creates a new local collection from the given (remote) collection info.
     *
     * @param owner          owner of the new local collection
     * @param client         the [LocalStorageClient]
     * @param fromCollection collection info
     *
     * @return the new local collection, or `null` if creation failed
     */
    suspend fun create(owner: OwnerT, client: LocalStorageClient, fromCollection: Collection): CollectionT?

    /**
     * Returns all local collections of the data store, including those which don't have a corresponding remote
     * [Collection] entry.
     *
     * @param owner  owner of the local collections
     * @param client the [LocalStorageClient]
     *
     * @return a list of all local collections
     * @throws at.bitfire.davdroid.sync.account.InvalidAccountException if the app account doesn't exist (address books only)
     */
    fun getAll(owner: OwnerT, client: LocalStorageClient): List<CollectionT>

    /**
     * Retrieves a local collection by its database collection ID.
     *
     * @param owner Owner of the local collection.
     * @param client The [LocalStorageClient] used to access the data store.
     * @param dbCollectionId The database collection ID which the requested local collection corresponds to.
     *
     * @return The local collection with the specified DB collection ID, or `null` if not found.
     */
    @WorkerThread
    fun getByDbCollectionId(owner: OwnerT, client: LocalStorageClient, dbCollectionId: Long): CollectionT?

    /**
     * Updates the local collection with the data from the given (remote) collection info.
     *
     * @param accountSettings settings of the account the collection belongs to
     * @param client          the [LocalStorageClient]
     * @param localCollection the local collection to update
     * @param fromCollection  collection info
     */
    fun update(accountSettings: AccountSettings, client: LocalStorageClient, localCollection: CollectionT, fromCollection: Collection)

    /**
     * Deletes the local collection.
     *
     * @param localCollection the local collection to delete
     */
    fun delete(localCollection: CollectionT)

}

/** Data store whose collections belong to a system account (calendars, tasks). */
interface SystemAccountDataStore<CollectionT: LocalCollection<*>>: LocalDataStore<CollectionT, Account> {

    /**
     * Assigns all local collections of [oldOwner] to [newOwner].
     *
     * @param oldOwner  old system account
     * @param newOwner  new system account
     * @param client    the [LocalStorageClient]
     */
    fun updateOwner(oldOwner: Account, newOwner: Account, @WillNotClose client: LocalStorageClient)

}

/** Data store whose collections belong to an app account (address books). */
interface AppAccountDataStore<CollectionT: LocalCollection<*>>: LocalDataStore<CollectionT, AccountId> {

    /**
     * Assigns all local collections of [oldOwner] to [newOwner].
     *
     * @param oldOwner  ID of the old app account
     * @param newOwner  ID of the new app account
     */
    fun updateOwner(oldOwner: AccountId, newOwner: AccountId)

}
