/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.accounts

import android.accounts.Account
import android.accounts.AccountManager
import androidx.test.platform.app.InstrumentationRegistry
import at.bitfire.davdroid.R.string.account_type
import at.bitfire.davdroid.db.Collection
import at.bitfire.davdroid.db.DbAccount
import at.bitfire.davdroid.db.DbAccountDao
import at.bitfire.davdroid.db.Service
import at.bitfire.davdroid.db.ServiceDao
import at.bitfire.davdroid.repository.DavCollectionRepository
import at.bitfire.davdroid.resource.local.LocalAddressBook
import at.bitfire.davdroid.resource.local.LocalAddressBookStore
import at.bitfire.davdroid.resource.local.LocalCalendar
import at.bitfire.davdroid.resource.local.LocalCalendarStore
import at.bitfire.davdroid.util.DavUtils.toUrl
import at.bitfire.synctools.util.setAndVerifyUserData
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.nulls.shouldNotBeNull
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import javax.inject.Inject

@HiltAndroidTest
class LegacyAccountMigrationTest {

    @get:Rule
    val hiltRule = HiltAndroidRule(this)

    @Inject
    lateinit var accountManager: AccountManager

    @Inject
    lateinit var androidAccountManager: AndroidAccountManager

    @Inject
    lateinit var davCollectionRepository: DavCollectionRepository

    @Inject
    lateinit var dbAccountDao: DbAccountDao

    @Inject
    lateinit var legacyAccountMigration: LegacyAccountMigration

    @Inject
    lateinit var localAddressBookStore: LocalAddressBookStore

    @Inject
    lateinit var localCalendarStore: LocalCalendarStore

    @Inject
    lateinit var serviceDao: ServiceDao

    @Before
    fun setUp() {
        hiltRule.inject()
    }

    @After
    fun tearDown() {
        removeLegacyAccount()
        removeAppAccount()
    }


    @Test
    fun migrate_shouldMigrateLegacyAccount() = runTest {
        val legacyAccount = createLegacyAccount()
        val collectionsHolder = createLegacyDatabaseEntries()
        createCalendar(collectionsHolder.calDavCollection)
        createAddressBook(collectionsHolder.cardDavCollection)

        legacyAccountMigration.migrate(legacyAccount)

        val dbAccount = getDbAccountByName().shouldNotBeNull()
        val accountId = DbAccountId(dbAccount.id)
        androidAccountManager.getAndroidAccount(accountId).shouldNotBeNull()
        serviceDao.getByAccountIdAndType(accountId, Service.TYPE_CALDAV).shouldNotBeNull()
        serviceDao.getByAccountIdAndType(accountId, Service.TYPE_CARDDAV).shouldNotBeNull()
        getLocalCalendarByCollectionId(accountId, collectionsHolder.calDavCollection.id).shouldNotBeNull()
        getLocalAddressBookByCollectionId(accountId, collectionsHolder.cardDavCollection.id).shouldNotBeNull()
    }


    private fun createLegacyAccount(): Account {
        val account = legacyAccount()

        val initialData = buildMap {
            put(KEY_SETTINGS_VERSION, "22")
            put(KEY_USERNAME, USERNAME)
            put(KEY_EVENT_COLORS, EVENT_COLORS)
        }

        accountManager.addAccountExplicitly(account, null, null).shouldBeTrue()

        for ((key, value) in initialData) {
            accountManager.setAndVerifyUserData(account, key, value)
        }
        accountManager.setPassword(account, PASSWORD)

        return account
    }

    private fun legacyAccount(): Account {
        val context = InstrumentationRegistry.getInstrumentation().targetContext

        val legacyAccountType = context.getString(account_type)
        val account = Account(ACCOUNT_NAME, legacyAccountType)
        return account
    }

    private fun createLegacyDatabaseEntries(): CollectionsHolder {
        val calDavService = Service(
            id = 0,
            accountName = ACCOUNT_NAME,
            accountId = null,
            type = Service.TYPE_CALDAV,
            principal = "https://domain.invalid/caldav/".toUrl()
        )
        val calDavServiceId = serviceDao.insertOrReplaceBlocking(calDavService)

        val calDavCollectionUrl = "https://domain.invalid/caldav/1/"
        val calDavCollection = Collection(
            serviceId = calDavServiceId,
            type = Collection.TYPE_CALENDAR,
            url = calDavCollectionUrl.toUrl()
        )
        davCollectionRepository.insertOrUpdateByUrl(calDavCollection)

        val cardDavService = Service(
            id = 0,
            accountName = ACCOUNT_NAME,
            accountId = null,
            type = Service.TYPE_CARDDAV,
            principal = "https://domain.invalid/carddav/".toUrl()
        )
        val cardDavServiceId = serviceDao.insertOrReplaceBlocking(cardDavService)

        val cardDavCollectionUrl = "https://domain.invalid/carddav/1/"
        val cardDavCollection = Collection(
            serviceId = cardDavServiceId,
            type = Collection.TYPE_ADDRESSBOOK,
            url = cardDavCollectionUrl.toUrl()
        )
        davCollectionRepository.insertOrUpdateByUrl(cardDavCollection)

        return CollectionsHolder(
            calDavCollection = davCollectionRepository.getByServiceAndUrl(calDavServiceId, calDavCollectionUrl)!!,
            cardDavCollection = davCollectionRepository.getByServiceAndUrl(cardDavServiceId, cardDavCollectionUrl)!!,
        )
    }

    private suspend fun createCalendar(collection: Collection) {
        val localStorageClient = localCalendarStore.acquireLocalStorageClient()
            ?: error("Couldn't acquire LocalStorageClient")

        localStorageClient.use {
            localCalendarStore.create(legacyAccount(), localStorageClient, collection)
        }
    }

    private suspend fun createAddressBook(cardDavCollection: Collection) {
        val localStorageClient = localAddressBookStore.acquireLocalStorageClient()
            ?: error("Couldn't acquire LocalStorageClient")

        localStorageClient.use {
            localAddressBookStore.create(LegacyAccount(legacyAccount()), localStorageClient, cardDavCollection)
        }
    }

    private suspend fun getDbAccountByName(): DbAccount? {
        return dbAccountDao.getFromName(ACCOUNT_NAME)
    }

    private fun getLocalCalendarByCollectionId(accountId: AccountId, collectionId: Long): LocalCalendar? {
        val account = androidAccountManager.getAndroidAccount(accountId)!!
        return localCalendarStore.acquireLocalStorageClient()!!.use { client ->
            localCalendarStore.getByDbCollectionId(account, client, collectionId)
        }
    }

    private fun getLocalAddressBookByCollectionId(accountId: AccountId, collectionId: Long): LocalAddressBook? {
        return localAddressBookStore.acquireLocalStorageClient()!!.use { client ->
            localAddressBookStore.getByDbCollectionId(accountId, client, collectionId)
        }
    }

    private fun removeLegacyAccount() = runBlocking {
        accountManager.removeAccountExplicitly(legacyAccount())
        @Suppress("DEPRECATION") serviceDao.deleteByAccount(ACCOUNT_NAME)
    }

    private fun removeAppAccount() = runBlocking {
        getDbAccountByName()?.let { dbAccountDao.delete(it.id) }
    }


    companion object {
        private const val ACCOUNT_NAME = "Test Account"

        private const val KEY_SETTINGS_VERSION = "version"
        private const val KEY_USERNAME = "user_name"
        private const val KEY_EVENT_COLORS = "event_colors"

        private const val USERNAME = "username"
        private const val PASSWORD = "password"
        private const val EVENT_COLORS = "1"
    }
}

private data class CollectionsHolder(
    val calDavCollection: Collection,
    val cardDavCollection: Collection,
)
