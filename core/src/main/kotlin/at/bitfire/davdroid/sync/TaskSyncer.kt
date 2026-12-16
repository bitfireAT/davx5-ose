/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.sync

import android.accounts.Account
import at.bitfire.davdroid.accounts.AccountId
import at.bitfire.davdroid.accounts.AndroidAccountManager
import at.bitfire.davdroid.db.Collection
import at.bitfire.davdroid.db.Service
import at.bitfire.davdroid.resource.local.LocalTaskList
import at.bitfire.davdroid.resource.local.LocalTaskListStore
import at.bitfire.davdroid.resource.remote.CalDavCollection
import at.bitfire.davdroid.resource.remote.CalendarQueryFilter
import at.bitfire.synctools.storage.LocalStorageClient
import at.bitfire.synctools.storage.TaskProvider
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import io.ktor.client.HttpClient
import java.util.logging.Level
import javax.annotation.WillNotClose

/**
 * Sync logic for tasks in CalDAV collections ({@code VTODO}).
 */
class TaskSyncer @AssistedInject constructor(
    @Assisted accountId: AccountId,
    @Assisted systemAccount: Account,
    @Assisted val providerName: TaskProvider.ProviderName,
    @Assisted resync: ResyncType?,
    @Assisted syncResult: SyncResult,
    @Assisted settings: SyncSettings,
    private val androidAccountManager: AndroidAccountManager,
    localTaskListStoreFactory: LocalTaskListStore.Factory,
    private val tasksAppManager: dagger.Lazy<TasksAppManager>,
    private val tasksSyncManagerFactory: TasksSyncManager.Factory,
) : Syncer<LocalTaskListStore, LocalTaskList>(accountId, systemAccount, resync, syncResult, settings) {

    @AssistedFactory
    interface Factory {
        fun create(
            accountId: AccountId,
            systemAccount: Account,
            providerName: TaskProvider.ProviderName,
            resyncType: ResyncType?,
            syncResult: SyncResult,
            settings: SyncSettings
        ): TaskSyncer
    }

    override val dataStore = localTaskListStoreFactory.create(providerName)

    override val serviceType: String
        get() = Service.TYPE_CALDAV


    override fun prepare(client: LocalStorageClient): Boolean {
        // Don't sync if task provider is too old
        try {
            TaskProvider.checkVersion(context, providerName)
        } catch (e: TaskProvider.ProviderTooOldException) {
            tasksAppManager.get().notifyProviderTooOld(e)
            syncResult.hardError = true
            return false // Don't sync
        }

        // make sure account can be seen by task provider
        androidAccountManager.ensureAccountVisibility(systemAccount, providerName.packageName)

        return true
    }

    override fun getDbSyncCollections(serviceId: Long): List<Collection> =
        collectionRepository.getSyncTaskLists(serviceId)

    override suspend fun syncCollection(
        client: LocalStorageClient,
        @WillNotClose httpClient: HttpClient,
        localCollection: LocalTaskList,
        remoteCollectionInfo: Collection
    ) {
        logger.log(
            Level.INFO,
            "Synchronizing task list {0} with database collection ID: {1}",
            arrayOf(localCollection.dmfsTaskList.id, localCollection.dbCollectionId)
        )

        val syncManager = tasksSyncManagerFactory.tasksSyncManager(
            accountId = accountId,
            httpClient = httpClient,
            syncResult = syncResult,
            localCollection = localCollection,
            collectionInfo = remoteCollectionInfo,
            remoteCollection = CalDavCollection(
                httpClient = httpClient,
                url = remoteCollectionInfo.url,
                filter = CalendarQueryFilter(components = listOf("VTODO"))
            ),
            resync = resync,
            settings = settings
        )
        syncManager.performSync()
    }

}