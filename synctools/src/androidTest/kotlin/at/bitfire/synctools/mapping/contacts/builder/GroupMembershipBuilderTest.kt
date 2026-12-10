/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.mapping.contacts.builder

import android.Manifest
import android.net.Uri
import android.provider.ContactsContract
import android.provider.ContactsContract.CommonDataKinds.GroupMembership
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.rule.GrantPermissionRule
import at.bitfire.synctools.mapping.contacts.Contact
import at.bitfire.synctools.storage.LocalStorageClient
import at.bitfire.synctools.storage.contacts.TestAddressBook
import at.bitfire.synctools.vcard.GroupMethod
import io.kotest.assertions.assertSoftly
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldBeSingle
import io.kotest.matchers.shouldBe
import org.junit.AfterClass
import org.junit.BeforeClass
import org.junit.ClassRule
import org.junit.Test

class GroupMembershipBuilderTest {

    @Test
    fun testCategories_GroupsAsCategories() {
        val addressBook = TestAddressBook.create(client)
        try {
            val contact = Contact().apply {
                categories += "TEST GROUP"
            }
            GroupMembershipBuilder(Uri.EMPTY, null, contact, addressBook, GroupMethod.CATEGORIES, false).build().also { result ->
                assertSoftly(result.shouldBeSingle()) {
                    values[GroupMembership.MIMETYPE] shouldBe GroupMembership.CONTENT_ITEM_TYPE
                    values[GroupMembership.GROUP_ROW_ID] shouldBe addressBook.findOrCreateGroup("TEST GROUP")
                }
            }
        } finally {
            TestAddressBook.remove(addressBook)
        }
    }

    @Test
    fun testCategories_GroupsAsVCards() {
        val addressBook = TestAddressBook.create(client)
        try {
            val contact = Contact().apply {
                categories += "TEST GROUP"
            }
            GroupMembershipBuilder(Uri.EMPTY, null, contact, addressBook, GroupMethod.GROUP_VCARDS, false).build().also { result ->
                // group membership is constructed during post-processing
                result.shouldBeEmpty()
            }
        } finally {
            TestAddressBook.remove(addressBook)
        }
    }


    companion object {

        @JvmField
        @ClassRule
        val permissionRule = GrantPermissionRule.grant(Manifest.permission.READ_CONTACTS, Manifest.permission.WRITE_CONTACTS)!!

        private lateinit var client: LocalStorageClient

        @BeforeClass
        @JvmStatic
        fun connect() {
            val context = InstrumentationRegistry.getInstrumentation().context
            val provider = context.contentResolver.acquireContentProviderClient(ContactsContract.AUTHORITY)!!
            client = LocalStorageClient(provider)
        }

        @AfterClass
        @JvmStatic
        fun disconnect() {
            client.close()
        }

    }

}
