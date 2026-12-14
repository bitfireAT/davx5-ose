/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.sync

import android.accounts.Account
import android.os.DeadObjectException
import at.bitfire.davdroid.accounts.AccountId
import at.bitfire.davdroid.accounts.LegacyAccount
import at.bitfire.davdroid.db.Collection
import at.bitfire.davdroid.resource.local.LocalDataStore
import at.bitfire.synctools.storage.LocalStorageClient
import at.bitfire.synctools.storage.LocalStorageException
import io.kotest.assertions.assertSoftly
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.impl.annotations.InjectMockKs
import io.mockk.impl.annotations.RelaxedMockK
import io.mockk.impl.annotations.SpyK
import io.mockk.junit4.MockKRule
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import io.mockk.verify
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import java.util.Optional
import java.util.logging.Logger

class SyncerTest {

    @get:Rule
    val mockkRule = MockKRule(this)

    @RelaxedMockK
    lateinit var logger: Logger

    val dataStore: LocalTestStore = mockk(relaxed = true)
    val client: LocalStorageClient = mockk(relaxed = true)
    val syncResult = SyncResult()

    private val systemAccount = Account("test", "test")
    private val accountId = LegacyAccount(systemAccount)

    @SpyK
    @InjectMockKs
    var syncer = TestSyncer(accountId, systemAccount, null, syncResult, SyncSettingsFixtures.default(), dataStore).apply {
        /* Dependencies that are only used by invoke(). They have to be set before the spy is created, because
        the spy only gets a copy of the fields, while the lazy syncNotificationManager still resolves them
        on the original object. */
        syncNotificationManagerFactory = mockk(relaxed = true)
        syncValidator = Optional.empty()
    }


    @Test
    fun testSync_prepare_fails() = runTest {
        every { syncer.prepare(client) } returns false
        coEvery { syncer.getSyncEnabledCollections() } returns emptyMap()

        // Should stop the sync after prepare returns false
        syncer.sync(client)
        verify(exactly = 1) { syncer.prepare(client) }
        coVerify(exactly = 0) { syncer.getSyncEnabledCollections() }
    }

    @Test
    fun testSync_prepare_succeeds() = runTest {
        every { syncer.prepare(client) } returns true
        coEvery { syncer.getSyncEnabledCollections() } returns emptyMap()

        // Should continue the sync after prepare returns true
        syncer.sync(client)
        verify(exactly = 1) { syncer.prepare(client) }
        coVerify(exactly = 1) { syncer.getSyncEnabledCollections() }
    }


    @Test
    fun testUpdateCollections_deletesCollection() = runTest {
        val localCollection = mockk<LocalTestCollection> {
            every { dbCollectionId } returns 0L
        }

        val localCollections = mutableListOf(localCollection)

        val result = syncer.updateCollections(mockk(), localCollections, emptyMap())

        verify(exactly = 1) { dataStore.delete(localCollection) }
        result.shouldBeEmpty()
    }

    @Test
    fun testUpdateCollections_updatesCollection() = runTest {
        val localCollection = mockk<LocalTestCollection> {
            every { dbCollectionId } returns 0L
        }
        val dbCollection = mockk<Collection> {
            every { id } returns 0L
        }
        val dbCollections = mapOf(0L to dbCollection)


        val result = syncer.updateCollections(client, listOf(localCollection), dbCollections)

        verify(exactly = 1) { dataStore.update(systemAccount, accountId, client, localCollection, dbCollection) }
        result shouldContainExactly listOf(localCollection)
    }

    @Test
    fun testUpdateCollections_findsNewCollection() = runTest {
        val dbCollection = mockk<Collection> {
            every { id } returns 0L
        }
        val localCollections = listOf(mockk<LocalTestCollection> {
            every { dbCollectionId } returns 0L
        })
        val dbCollections = listOf(dbCollection)
        val dbCollectionsMap = mapOf(dbCollection.id to dbCollection)
        coEvery { syncer.createLocalCollections(client, dbCollections) } returns localCollections


        val result = syncer.updateCollections(client, emptyList(), dbCollectionsMap)

        result.map { it.dbCollectionId } shouldContainExactly listOf(dbCollection.id)
    }


    @Test
    fun testCreateLocalCollections() = runTest {
        val localCollection = mockk<LocalTestCollection>()
        val dbCollection = mockk<Collection>()
        coEvery { dataStore.create(client, dbCollection) } returns localCollection

        // Should return list of newly created local collections
        val result = syncer.createLocalCollections(client, listOf(dbCollection))
        result shouldBe listOf(localCollection)
    }


    @Test
    fun testSyncCollectionContents() = runTest {
        val dbCollection1 = mockk<Collection>()
        val dbCollection2 = mockk<Collection>()
        val dbCollections = mapOf(
            0L to dbCollection1,
            1L to dbCollection2
        )
        val localCollection1 = mockk<LocalTestCollection> { every { dbCollectionId } returns 0L }
        val localCollection2 = mockk<LocalTestCollection> { every { dbCollectionId } returns 1L }
        val localCollections = listOf(localCollection1, localCollection2)
        every { localCollection1.dbCollectionId } returns 0L
        every { localCollection2.dbCollectionId } returns 1L
        coEvery { syncer.syncCollection(client, any(), any()) } just runs

        // Should call the collection content sync on both collections
        syncer.syncCollectionContents(client, localCollections, dbCollections)
        coVerify(exactly = 1) { syncer.syncCollection(client, localCollection1, dbCollection1) }
        coVerify(exactly = 1) { syncer.syncCollection(client, localCollection2, dbCollection2) }
    }

    @Test
    fun testSyncCollectionContents_authenticationFailed_skipsRemainingCollections() = runTest {
        val dbCollection1 = mockk<Collection>()
        val dbCollection2 = mockk<Collection>()
        val dbCollections = mapOf(
            0L to dbCollection1,
            1L to dbCollection2
        )
        val localCollection1 = mockk<LocalTestCollection> { every { dbCollectionId } returns 0L }
        val localCollection2 = mockk<LocalTestCollection> { every { dbCollectionId } returns 1L }
        coEvery { syncer.syncCollection(client, localCollection1, any()) } answers {
            syncResult.authenticationFailed = true
        }

        syncer.syncCollectionContents(client, listOf(localCollection1, localCollection2), dbCollections)

        coVerify(exactly = 1) { syncer.syncCollection(client, localCollection1, dbCollection1) }
        coVerify(exactly = 0) { syncer.syncCollection(client, localCollection2, any()) }
    }


    @Test
    fun testInvoke_cancellation_isRethrown() = runTest {
        every { dataStore.acquireLocalStorageClient(any()) } returns client
        coEvery { syncer.sync(client) } throws CancellationException()


        shouldThrow<CancellationException> {
            syncer()
        }

        syncResult.hasError.shouldBeFalse()
    }

    @Test
    fun testInvoke_deadObjectException_isSoftError() = runTest {
        every { dataStore.acquireLocalStorageClient(any()) } returns client
        coEvery { syncer.sync(client) } throws
                LocalStorageException("Couldn't access local storage", DeadObjectException(), softError = true)

        syncer()

        assertSoftly(syncResult) {
            softError.shouldBeTrue()
            hardError.shouldBeFalse()
        }
    }

    @Test
    fun testInvoke_unclassifiedException_isHardError() = runTest {
        every { dataStore.acquireLocalStorageClient(any()) } returns client
        coEvery { syncer.sync(client) } throws Exception("Some unexpected problem")

        syncer()

        assertSoftly(syncResult) {
            hardError.shouldBeTrue()
            softError.shouldBeFalse()
        }
    }


    // Test helpers

    class TestSyncer(
        accountId: AccountId,
        systemAccount: Account,
        resyncType: ResyncType?,
        syncResult: SyncResult,
        settings: SyncSettings,
        theDataStore: LocalTestStore
    ) : Syncer<LocalTestStore, LocalTestCollection>(accountId, systemAccount, resyncType, syncResult, settings) {

        override val dataStore: LocalTestStore =
            theDataStore

        override val serviceType: String
            get() = throw NotImplementedError()

        override fun prepare(client: LocalStorageClient): Boolean =
            throw NotImplementedError()

        override fun getDbSyncCollections(serviceId: Long): List<Collection> =
            throw NotImplementedError()

        override suspend fun syncCollection(
            client: LocalStorageClient,
            localCollection: LocalTestCollection,
            remoteCollectionInfo: Collection
        ) {
            throw NotImplementedError()
        }

    }

    class LocalTestStore : LocalDataStore<LocalTestCollection> {

        override val authority: String
            get() = throw NotImplementedError()

        override fun acquireLocalStorageClient(throwOnMissingPermissions: Boolean): LocalStorageClient? {
            throw NotImplementedError()
        }

        override suspend fun create(
            client: LocalStorageClient,
            fromCollection: Collection
        ): LocalTestCollection? {
            throw NotImplementedError()
        }

        override fun getAll(
            systemAccount: Account,
            accountId: AccountId,
            client: LocalStorageClient
        ): List<LocalTestCollection> {
            throw NotImplementedError()
        }

        override fun getByDbCollectionId(
            systemAccount: Account,
            accountId: AccountId,
            client: LocalStorageClient,
            dbCollectionId: Long
        ): LocalTestCollection? {
            throw NotImplementedError()
        }

        override fun update(
            systemAccount: Account,
            accountId: AccountId,
            client: LocalStorageClient,
            localCollection: LocalTestCollection,
            fromCollection: Collection
        ) {
            throw NotImplementedError()
        }

        override fun delete(localCollection: LocalTestCollection) {
            throw NotImplementedError()
        }

        override fun updateAccount(oldAccount: Account, newAccount: Account, client: LocalStorageClient?) {
            throw NotImplementedError()
        }

    }

}
