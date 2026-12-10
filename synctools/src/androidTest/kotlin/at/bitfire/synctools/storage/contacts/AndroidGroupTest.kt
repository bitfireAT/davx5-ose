/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.storage.contacts

import android.Manifest
import android.provider.ContactsContract
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.rule.GrantPermissionRule
import at.bitfire.synctools.mapping.contacts.Contact
import at.bitfire.synctools.storage.LocalStorageClient
import io.kotest.assertions.assertSoftly
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldBeSingle
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.AfterClass
import org.junit.Before
import org.junit.BeforeClass
import org.junit.ClassRule
import org.junit.Test

class AndroidGroupTest {

    companion object {
        @JvmField
        @ClassRule
        val permissionRule = GrantPermissionRule.grant(Manifest.permission.READ_CONTACTS, Manifest.permission.WRITE_CONTACTS)!!

        private lateinit var client: LocalStorageClient
        private lateinit var addressBook: AndroidAddressBook

        @BeforeClass
        @JvmStatic
        fun connect() {
            val context = InstrumentationRegistry.getInstrumentation().context
            val provider = context.contentResolver.acquireContentProviderClient(ContactsContract.AUTHORITY)!!
            client = LocalStorageClient(provider)
            client.shouldNotBeNull()

            addressBook = TestAddressBook.create(client)
        }

        @AfterClass
        @JvmStatic
        fun disconnect() {
            TestAddressBook.remove(addressBook)
            client.close()
        }
    }

    @Before
    fun setUp() {
        removeGroups()
    }

    @After
    fun tearDown() {
        removeGroups()
    }

    private fun removeGroups() = runBlocking {
        addressBook.client.delete(addressBook.groupsSyncUri(), null, null)
        addressBook.countGroups(null, null) shouldBe 0
    }


    @Test
    fun testCreateReadDeleteGroup() = runTest {
        val contact = Contact()
        contact.displayName = "at.bitfire.vcard4android-AndroidGroupTest"
        contact.note = "(test group)"

        // ensure we start without this group
        addressBook.countGroups("${ContactsContract.Groups.TITLE}=?", arrayOf(contact.displayName!!)) shouldBe 0

        // create group
        val group = AndroidGroup(addressBook, contact, null, null)
        group.add()
        val groups =
            addressBook.queryGroups("${ContactsContract.Groups.TITLE}=?", arrayOf(contact.displayName!!)).toList()
        val contact2 = groups.shouldBeSingle().getContact()
        assertSoftly(contact2) {
            displayName shouldBe contact.displayName
            note shouldBe contact.note
        }

        // delete group
        group.delete()
        addressBook.countGroups("${ContactsContract.Groups.TITLE}=?", arrayOf(contact.displayName!!)) shouldBe 0
    }

    @Test
    fun testAdd_readOnly() = runTest {
        addressBook.readOnly = true

        val contact = Contact()
        contact.displayName = "at.bitfire.vcard4android-AndroidGroupTest"
        contact.note = "(test group)"

        // ensure we start without this group
        addressBook.countGroups("${ContactsContract.Groups.TITLE}=?", arrayOf(contact.displayName!!)) shouldBe 0

        // create group
        val group = AndroidGroup(addressBook, contact, null, null)
        group.add()
        addressBook.countGroups("${ContactsContract.Groups.GROUP_IS_READ_ONLY}=?", arrayOf("1")) shouldBe 1

        // delete group
        group.delete()
        addressBook.countGroups("${ContactsContract.Groups.TITLE}=?", arrayOf(contact.displayName!!)) shouldBe 0
    }

    @Test
    fun testAdd_notReadOnly() = runTest {
        addressBook.readOnly = false

        val contact = Contact()
        contact.displayName = "at.bitfire.vcard4android-AndroidGroupTest"
        contact.note = "(test group)"

        // ensure we start without this group
        addressBook.countGroups("${ContactsContract.Groups.TITLE}=?", arrayOf(contact.displayName!!)) shouldBe 0

        // create group
        val group = AndroidGroup(addressBook, contact, null, null)
        group.add()
        addressBook.countGroups("${ContactsContract.Groups.GROUP_IS_READ_ONLY}=?", arrayOf("0")) shouldBe 1

        // delete group
        group.delete()
        addressBook.countGroups("${ContactsContract.Groups.TITLE}=?", arrayOf(contact.displayName!!)) shouldBe 0
    }

    @Test
    fun testGetMembers_empty() {
        val group = AndroidGroup(addressBook, Contact().apply { displayName = "Test Group" })
        group.add()

        group.getMembers().shouldBeEmpty()
    }

    @Test
    fun testGetMembers() {
        val group = AndroidGroup(addressBook, Contact().apply { displayName = "Test Group" })
        group.add()

        val contact = AndroidContact(addressBook, Contact().apply { displayName = "Test Contact" }, null, null, 0)
        contact.add()

        val batch = ContactsBatchOperation(addressBook.client)
        contact.addToGroup(batch, group.id!!)
        batch.commit()

        val members = group.getMembers()
        members.shouldBeSingle() shouldBe contact.id
    }

}
