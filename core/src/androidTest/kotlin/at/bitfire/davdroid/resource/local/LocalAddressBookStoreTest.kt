/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.resource.local

import android.accounts.Account
import android.accounts.AccountManager
import android.content.Context
import at.bitfire.davdroid.R
import at.bitfire.davdroid.accounts.DbAccountId
import at.bitfire.davdroid.accounts.LegacyAccount
import at.bitfire.davdroid.db.AppDatabase
import at.bitfire.davdroid.db.Collection
import at.bitfire.davdroid.db.DbAccount
import at.bitfire.davdroid.db.Service
import at.bitfire.davdroid.sync.account.TestAccount
import at.bitfire.davdroid.util.DavUtils.toUrl
import at.bitfire.synctools.storage.LocalStorageClient
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import io.kotest.assertions.assertSoftly
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.impl.annotations.RelaxedMockK
import io.mockk.junit4.MockKRule
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import javax.inject.Inject

@HiltAndroidTest
class LocalAddressBookStoreTest {

    @Inject @ApplicationContext
    lateinit var context: Context

    @Inject
    lateinit var db: AppDatabase

    @Inject
    lateinit var localAddressBookStore: LocalAddressBookStore

    @RelaxedMockK
    lateinit var client: LocalStorageClient

    @Inject
    lateinit var accountManager: AccountManager

    @Inject
    lateinit var addressBookAccountManager: AddressBookAccountManager

    @get:Rule
    val hiltRule = HiltAndroidRule(this)

    @get:Rule
    val mockkRule = MockKRule(this)

    lateinit var addressBookAccountType: String

    lateinit var addressBookAccount: Account
    lateinit var accountId: LegacyAccount
    lateinit var service: Service

    @Before
    fun setUp() {
        hiltRule.inject()

        addressBookAccountType = context.getString(R.string.account_type_address_book)

        accountId = LegacyAccount(TestAccount.create())
        service = Service(
            id = 200,
            accountName = accountId.androidAccount.name,
            type = Service.TYPE_CARDDAV,
            principal = null
        )
        db.serviceDao().insertOrReplaceBlocking(service)
        addressBookAccount = Account(
            "MrRobert@example.com",
            addressBookAccountType
        )
    }

    @After
    fun tearDown() {
        TestAccount.remove(accountId.androidAccount)
        removeAddressBooks()
    }


    @Test
    fun test_accountName_removesSpecialChars() {
        // Should remove iso control characters and `, ", ',
        val collection = mockk<Collection> {
            every { id } returns 1
            every { url } returns "https://example.com/addressbook/funnyfriends/".toUrl()
            every { displayName } returns "手 M's_\"F-e\"\\(´д`)/;æøå% äöü #42"
            every { serviceId } returns service.id
        }

        val result = localAddressBookStore.accountName(collection)

        result shouldBe "手 Ms_F-e\\(´д)/;æøå% äöü #42 (Test Account) #1"
    }

    @Test
    fun test_accountName_missingService() {
        val collection = mockk<Collection> {
            every { id } returns 42
            every { url } returns "https://example.com/addressbook/funnyfriends/".toUrl()
            every { displayName } returns null
            every { serviceId } returns 404     // missing service
        }

        val result = localAddressBookStore.accountName(collection)

        result shouldBe "funnyfriends #42"
    }

    @Test
    fun test_accountName_missingDisplayName() {
        val collection = mockk<Collection> {
            every { id } returns 42
            every { url } returns "https://example.com/addressbook/funnyfriends/".toUrl()
            every { displayName } returns null
            every { serviceId } returns service.id
        }
        val result = localAddressBookStore.accountName(collection)

        result shouldBe "funnyfriends (${accountId.androidAccount.name}) #42"
    }

    @Test
    fun test_accountName_missingDisplayNameAndService() {
        val collection = mockk<Collection> {
            every { id } returns 1
            every { url } returns "https://example.com/addressbook/funnyfriends/".toUrl()
            every { displayName } returns null
            every { serviceId } returns 404     // missing service
        }

        val result = localAddressBookStore.accountName(collection)

        result shouldBe "funnyfriends #1"
    }

    @Test
    fun test_create_ReadOnly() = runTest {
        val collection = mockk<Collection>(relaxed = true) {
            every { serviceId } returns service.id
            every { id } returns 1
            every { url } returns "https://example.com/addressbook/funnyfriends/".toUrl()
            every { readOnly() } returns true
        }

        val addrBook = localAddressBookStore.create(client, collection)!!

        assertSoftly(addrBook) {
            addressBookAccount shouldBe Account("funnyfriends (Test Account) #1", addressBookAccountType)
            readOnly.shouldBeTrue()
        }
    }

    @Test
    fun test_create_ReadWrite() = runTest {
        val collection = mockk<Collection>(relaxed = true) {
            every { serviceId } returns service.id
            every { id } returns 1
            every { url } returns "https://example.com/addressbook/funnyfriends/".toUrl()
            every { readOnly() } returns false
        }

        val addrBook = localAddressBookStore.create(client, collection)!!

        assertSoftly(addrBook) {
            addressBookAccount shouldBe Account("funnyfriends (Test Account) #1", addressBookAccountType)
            readOnly.shouldBeFalse()
        }
    }


    @Test
    fun test_getAll_differentAccount() {
        val id = db.dbAccountDao().insertBlocking(DbAccount(name = "irrelevant", systemAccountId = "systemAccountId"))
        addressBookAccountManager.create(DbAccountId(id), "unrelated", 2L)

        val result = localAddressBookStore.getAll(accountId.androidAccount, accountId, client)

        result.shouldBeEmpty()
    }

    @Test
    fun test_getAll_sameAccount() {
        addressBookAccountManager.create(accountId, addressBookAccount.name, collectionId = 1)

        val result = localAddressBookStore.getAll(accountId.androidAccount, accountId, client)

        result.map { it.addressBookAccount } shouldContainExactly listOf(addressBookAccount)
    }


    /**
     * Tests the calculation of read only state is correct
     */
    @Test
    fun test_shouldBeReadOnly() {
        val collectionReadOnly = mockk<Collection> { every { readOnly() } returns true }
        val collectionNotReadOnly = mockk<Collection> { every { readOnly() } returns false }

        val results = listOf(
            LocalAddressBookStore.shouldBeReadOnly(collectionReadOnly, false),
            LocalAddressBookStore.shouldBeReadOnly(collectionReadOnly, true),
            LocalAddressBookStore.shouldBeReadOnly(collectionNotReadOnly, false),
            LocalAddressBookStore.shouldBeReadOnly(collectionNotReadOnly, true)
        )

        results shouldContainExactly listOf(true, true, false, true)
    }


    // helpers

    private fun removeAddressBooks() {
        accountManager.getAccountsByType(addressBookAccountType).forEach {
            accountManager.removeAccountExplicitly(it)
        }
    }

}