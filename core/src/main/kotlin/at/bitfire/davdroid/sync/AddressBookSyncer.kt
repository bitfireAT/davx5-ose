/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.sync

import android.accounts.Account
import android.provider.ContactsContract
import at.bitfire.davdroid.accounts.AccountId
import at.bitfire.davdroid.db.Collection
import at.bitfire.davdroid.db.Service
import at.bitfire.davdroid.di.qualifier.IoDispatcher
import at.bitfire.davdroid.resource.local.AddressBookAccountManager
import at.bitfire.davdroid.resource.local.LocalAddressBook
import at.bitfire.davdroid.resource.local.LocalAddressBookStore
import at.bitfire.davdroid.resource.remote.CardDavCollection
import at.bitfire.synctools.storage.LocalStorageClient
import at.bitfire.synctools.storage.contacts.AddressContract.asSyncAdapter
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import io.ktor.client.HttpClient
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.util.logging.Level
import javax.annotation.WillNotClose
import javax.inject.Provider

/**
 * Sync logic for address books
 */
class AddressBookSyncer @AssistedInject constructor(
    @Assisted accountId: AccountId,
    @Assisted systemAccount: Account,
    @Assisted resync: ResyncType?,
    @Assisted val syncFrameworkUpload: Boolean,
    @Assisted syncResult: SyncResult,
    @Assisted settings: SyncSettings,
    private val addressBookAccountManager: Provider<AddressBookAccountManager>,
    addressBookStore: LocalAddressBookStore,
    private val contactsSyncManagerFactory: ContactsSyncManager.Factory,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher
) : Syncer<LocalAddressBookStore, LocalAddressBook>(accountId, systemAccount, resync, syncResult, settings) {

    @AssistedFactory
    interface Factory {
        fun create(
            accountId: AccountId,
            systemAccount: Account,
            resyncType: ResyncType?,
            syncFrameworkUpload: Boolean,
            syncResult: SyncResult,
            settings: SyncSettings
        ): AddressBookSyncer
    }

    override val dataStore = addressBookStore

    override val serviceType: String
        get() = Service.TYPE_CARDDAV


    override fun getDbSyncCollections(serviceId: Long): List<Collection> =
        collectionRepository.getByServiceAndSync(serviceId)

    override suspend fun syncCollection(
        client: LocalStorageClient,
        @WillNotClose httpClient: HttpClient,
        localCollection: LocalAddressBook,
        remoteCollectionInfo: Collection
    ) {
        logger.log(Level.INFO, "Synchronizing address book: {0}", arrayOf(localCollection.addressBookAccount.name))
        syncAddressBook(
            accountId = accountId,
            addressBook = localCollection,
            httpClient = httpClient,
            client = client,
            syncResult = syncResult,
            collection = remoteCollectionInfo
        )
    }

    /**
     * Synchronizes an address book.
     *
     * Sync errors of the address book contents are handled (logged, notified, recorded in [syncResult])
     * by [SyncManager] itself. Everything it re-throws – as well as exceptions of
     * [handleGroupMethodChange] – is passed on to [invoke], which classifies it.
     *
     * @param addressBook       local address book
     * @param httpClient        HTTP client to use for network requests
     * @param client            [LocalStorageClient] to access android contacts
     * @param syncResult        stores hard and soft sync errors
     * @param collection        the database collection associated with this address book
     */
    private suspend fun syncAddressBook(
        accountId: AccountId,
        addressBook: LocalAddressBook,
        httpClient: HttpClient,
        client: LocalStorageClient,
        syncResult: SyncResult,
        collection: Collection
    ) {
        handleGroupMethodChange(addressBook, client)

        val syncManager = contactsSyncManagerFactory.contactsSyncManager(
            accountId = accountId,
            httpClient = httpClient,
            syncResult = syncResult,
            client = client,
            localAddressBook = addressBook,
            collectionInfo = collection,
            remoteCollection = CardDavCollection(httpClient, collection.url),
            resync = resync,
            syncFrameworkUpload = syncFrameworkUpload,
            settings = settings
        )
        syncManager.performSync()

        logger.info("Contacts sync complete")
    }

    private suspend fun handleGroupMethodChange(
        addressBook: LocalAddressBook,
        client: LocalStorageClient
    ) {
        withContext(ioDispatcher) {
            handleGroupMethodChangeBlocking(addressBook, client)
        }
    }

    private fun handleGroupMethodChangeBlocking(
        addressBook: LocalAddressBook,
        client: LocalStorageClient
    ) {
        val groupMethod = settings.groupMethod.name

        val addressBookAccount = addressBook.addressBookAccount
        val addressBookAccountManager = addressBookAccountManager.get()
        addressBookAccountManager.getProperty(addressBookAccount, PREVIOUS_GROUP_METHOD)?.let { previousGroupMethod ->
            if (previousGroupMethod != groupMethod) {
                logger.info("Group method changed, deleting all local contacts/groups")

                // delete all local contacts and groups so that they will be downloaded again
                client.delete(
                    ContactsContract.RawContacts.CONTENT_URI.asSyncAdapter(addressBookAccount),
                    null,
                    null
                )
                client.delete(
                    ContactsContract.Groups.CONTENT_URI.asSyncAdapter(addressBookAccount),
                    null,
                    null
                )

                // reset sync state
                addressBook.syncState = null
            }
        }
        addressBookAccountManager.setProperty(addressBookAccount, PREVIOUS_GROUP_METHOD, groupMethod)
    }


    companion object {

        const val PREVIOUS_GROUP_METHOD = "previous_group_method"

    }

}