/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.storage.contacts

import android.Manifest
import android.content.ContentUris
import android.content.ContentValues
import android.content.Entity
import android.graphics.BitmapFactory
import android.provider.ContactsContract
import android.provider.ContactsContract.Groups
import android.provider.ContactsContract.RawContacts
import androidx.core.content.contentValuesOf
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.rule.GrantPermissionRule
import at.bitfire.synctools.mapping.contacts.TestUtils
import at.bitfire.synctools.storage.LocalStorageClient
import at.bitfire.synctools.test.shouldMatchIgnoringExtraFields
import io.kotest.assertions.assertSoftly
import io.kotest.assertions.withClue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.AfterClass
import org.junit.BeforeClass
import org.junit.ClassRule
import org.junit.Test

class AndroidAddressBookTest {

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
            client.shouldNotBeNull()
        }

        @AfterClass
        @JvmStatic
        fun disconnect() {
            client.close()
        }
    }


    @Test
    fun testCountRawContacts_empty() {
        val addressBook = TestAddressBook.create(client)
        try {
            val count = addressBook.countRawContacts(null, null)

            count shouldBe 0
        } finally {
            TestAddressBook.remove(addressBook)
        }
    }

    @Test
    fun testCountContacts_withRawContacts() {
        val addressBook = TestAddressBook.create(client)
        try {
            addressBook.addRawContact(Entity(contentValuesOf(RawContacts.DISPLAY_NAME_PRIMARY to "Test Contact 1")))
            addressBook.addRawContact(Entity(contentValuesOf(RawContacts.DISPLAY_NAME_PRIMARY to "Test Contact 2")))

            val count = addressBook.countRawContacts(null, null)

            count shouldBe 2
        } finally {
            TestAddressBook.remove(addressBook)
        }
    }

    @Test
    fun testCountRawContacts_withFilter() {
        val addressBook = TestAddressBook.create(client)
        try {
            addressBook.addRawContact(
                Entity(
                    contentValuesOf(
                        RawContacts.DISPLAY_NAME_PRIMARY to "Filter Test 1",
                        AddressContract.RawContactColumns.UID to "test-uid-1"
                    )
                )
            )
            addressBook.addRawContact(
                Entity(
                    contentValuesOf(
                        RawContacts.DISPLAY_NAME_PRIMARY to "Filter Test 2",
                        AddressContract.RawContactColumns.UID to "test-uid-2"
                    )
                )
            )

            val filteredCount = addressBook.countRawContacts("${AddressContract.RawContactColumns.UID}=?", arrayOf("test-uid-1"))
            filteredCount shouldBe 1

            val noMatchCount = addressBook.countRawContacts("${AddressContract.RawContactColumns.UID}=?", arrayOf("non-existent"))
            noMatchCount shouldBe 0
        } finally {
            TestAddressBook.remove(addressBook)
        }
    }


    // queryRawContactRows

    @Test
    fun testQueryRawContactRows_empty() = runTest {
        val addressBook = TestAddressBook.create(client)
        try {
            val rows = addressBook.queryRawContactRows().toList()

            rows.shouldBeEmpty()
        } finally {
            TestAddressBook.remove(addressBook)
        }
    }

    @Test
    fun testQueryRawContactRows_all() = runTest {
        val addressBook = TestAddressBook.create(client)
        try {
            val id1 = addressBook.addRawContact(Entity(contentValuesOf(RawContacts.DISPLAY_NAME_PRIMARY to "Row Contact 1")))
            val id2 = addressBook.addRawContact(Entity(contentValuesOf(RawContacts.DISPLAY_NAME_PRIMARY to "Row Contact 2")))

            val ids = addressBook.queryRawContactRows().toList().map { it.getAsLong(RawContacts._ID) }

            ids.toSet() shouldBe setOf(id1, id2)
        } finally {
            TestAddressBook.remove(addressBook)
        }
    }

    @Test
    fun testQueryRawContactRows_filter() = runTest {
        val addressBook = TestAddressBook.create(client)
        try {
            val id1 = addressBook.addRawContact(Entity(contentValuesOf(
                RawContacts.DISPLAY_NAME_PRIMARY to "Row Filter 1",
                AddressContract.RawContactColumns.UID to "row-uid-1"
            )))
            addressBook.addRawContact(
                Entity(
                    contentValuesOf(
                RawContacts.DISPLAY_NAME_PRIMARY to "Row Filter 2",
                AddressContract.RawContactColumns.UID to "row-uid-2"
            )))

            val ids =
                addressBook.queryRawContactRows("${AddressContract.RawContactColumns.UID}=?", arrayOf("row-uid-1"))
                    .toList().map { it.getAsLong(RawContacts._ID) }

            ids shouldBe listOf(id1)
        } finally {
            TestAddressBook.remove(addressBook)
        }
    }


    // updateRawContactRows

    @Test
    fun testUpdateRawContactRows_all() = runTest {
        val addressBook = TestAddressBook.create(client)
        try {
            addressBook.addRawContact(Entity(contentValuesOf(RawContacts.DISPLAY_NAME_PRIMARY to "Update Contact 1")))
            addressBook.addRawContact(Entity(contentValuesOf(RawContacts.DISPLAY_NAME_PRIMARY to "Update Contact 2")))

            val batch = ContactsBatchOperation(client)
            addressBook.updateRawContactRows(contentValuesOf(AddressContract.RawContactColumns.UID to "updated-uid"), null, null, batch)
            batch.commit()

            val uids =
                addressBook.queryRawContactRows().toList().map { it.getAsString(AddressContract.RawContactColumns.UID) }
            uids.count { it == "updated-uid" } shouldBe 2
        } finally {
            TestAddressBook.remove(addressBook)
        }
    }

    @Test
    fun testUpdateRawContactRows_filter() = runTest {
        val addressBook = TestAddressBook.create(client)
        try {
            val id1 = addressBook.addRawContact(Entity(contentValuesOf(RawContacts.DISPLAY_NAME_PRIMARY to "Update Filter 1")))
            val id2 = addressBook.addRawContact(Entity(contentValuesOf(RawContacts.DISPLAY_NAME_PRIMARY to "Update Filter 2")))

            val batch = ContactsBatchOperation(client)
            addressBook.updateRawContactRows(
                contentValuesOf(AddressContract.RawContactColumns.UID to "only-id1"),
                "${RawContacts._ID}=?", arrayOf(id1.toString()),
                batch
            )
            batch.commit()

            var uid1: String? = "not-set"
            var uid2: String? = "not-set"
            addressBook.queryRawContactRows().toList().forEach { values ->
                when (values.getAsLong(RawContacts._ID)) {
                    id1 -> uid1 = values.getAsString(AddressContract.RawContactColumns.UID)
                    id2 -> uid2 = values.getAsString(AddressContract.RawContactColumns.UID)
                }
            }
            uid1 shouldBe "only-id1"
            uid2.shouldBeNull()
        } finally {
            TestAddressBook.remove(addressBook)
        }
    }


    // queryGroupRows

    @Test
    fun testQueryGroupRows_empty() = runTest {
        val addressBook = TestAddressBook.create(client)
        try {
            val rows = addressBook.queryGroupRows().toList()

            rows.shouldBeEmpty()
        } finally {
            TestAddressBook.remove(addressBook)
        }
    }

    @Test
    fun testQueryGroupRows_all() = runTest {
        val addressBook = TestAddressBook.create(client)
        try {
            val id1 = addressBook.findOrCreateGroup("Iterate Group 1")
            val id2 = addressBook.findOrCreateGroup("Iterate Group 2")

            val ids = addressBook.queryGroupRows().toList().map { it.getAsLong(Groups._ID) }

            ids.toSet() shouldBe setOf(id1, id2)
        } finally {
            TestAddressBook.remove(addressBook)
        }
    }

    @Test
    fun testQueryGroupRows_filter() = runTest {
        val addressBook = TestAddressBook.create(client)
        try {
            val id1 = addressBook.findOrCreateGroup("Iterate Filter Group 1")
            addressBook.findOrCreateGroup("Iterate Filter Group 2")

            val ids = addressBook.queryGroupRows(null, "${Groups._ID}=?", arrayOf(id1.toString()))
                .toList().map { it.getAsLong(Groups._ID) }

            ids shouldBe listOf(id1)
        } finally {
            TestAddressBook.remove(addressBook)
        }
    }


    // updateGroups

    @Test
    fun testUpdateGroups_all() {
        val addressBook = TestAddressBook.create(client)
        try {
            addressBook.findOrCreateGroup("Update Group 1")
            addressBook.findOrCreateGroup("Update Group 2")

            val batch = ContactsBatchOperation(client)
            addressBook.updateGroups(contentValuesOf(AddressContract.GroupColumns.ETAG to "updated-etag"), null, null, batch)
            batch.commit()

            var count = 0
            client.query(addressBook.groupsSyncUri(), arrayOf(AddressContract.GroupColumns.ETAG), null, null, null)!!.use { cursor ->
                while (cursor.moveToNext())
                    if (cursor.getString(0) == "updated-etag") count++
            }
            count shouldBe 2
        } finally {
            TestAddressBook.remove(addressBook)
        }
    }

    @Test
    fun testUpdateGroups_filter() {
        val addressBook = TestAddressBook.create(client)
        try {
            val id1 = addressBook.findOrCreateGroup("Filter Group 1")
            val id2 = addressBook.findOrCreateGroup("Filter Group 2")

            val batch = ContactsBatchOperation(client)
            addressBook.updateGroups(
                contentValuesOf(AddressContract.GroupColumns.ETAG to "only-group1"),
                "${Groups._ID}=?", arrayOf(id1.toString()),
                batch
            )
            batch.commit()

            var etag1: String? = null
            var etag2: String? = "not-set"
            client.query(addressBook.groupsSyncUri(), arrayOf(Groups._ID, AddressContract.GroupColumns.ETAG), null, null, null)!!.use { cursor ->
                while (cursor.moveToNext()) {
                    when (cursor.getLong(0)) {
                        id1 -> etag1 = cursor.getString(1)
                        id2 -> etag2 = cursor.getString(1)
                    }
                }
            }
            etag1 shouldBe "only-group1"
            etag2.shouldBeNull()
        } finally {
            TestAddressBook.remove(addressBook)
        }
    }


    // deleteGroups

    @Test
    fun testDeleteGroups_all() {
        val addressBook = TestAddressBook.create(client)
        try {
            addressBook.findOrCreateGroup("Delete Group 1")
            addressBook.findOrCreateGroup("Delete Group 2")

            val batch = ContactsBatchOperation(client)
            addressBook.deleteGroups(null, null, batch)
            batch.commit()

            client.query(addressBook.groupsSyncUri(), arrayOf(Groups._ID), null, null, null)!!.use { cursor ->
                cursor.count shouldBe 0
            }
        } finally {
            TestAddressBook.remove(addressBook)
        }
    }

    @Test
    fun testDeleteGroups_filter() {
        val addressBook = TestAddressBook.create(client)
        try {
            val id1 = addressBook.findOrCreateGroup("Delete Filter Group 1")
            val id2 = addressBook.findOrCreateGroup("Delete Filter Group 2")

            val batch = ContactsBatchOperation(client)
            addressBook.deleteGroups("${Groups._ID}=?", arrayOf(id1.toString()), batch)
            batch.commit()

            client.query(addressBook.groupsSyncUri(), arrayOf(Groups._ID), null, null, null)!!.use { cursor ->
                cursor.count shouldBe 1
                cursor.moveToNext() shouldBe true
                cursor.getLong(0) shouldBe id2
            }
        } finally {
            TestAddressBook.remove(addressBook)
        }
    }


    // deleteRawContacts

    @Test
    fun testDeleteRawContacts_all() {
        val addressBook = TestAddressBook.create(client)
        try {
            addressBook.addRawContact(Entity(contentValuesOf(RawContacts.DISPLAY_NAME_PRIMARY to "Delete Contact 1")))
            addressBook.addRawContact(Entity(contentValuesOf(RawContacts.DISPLAY_NAME_PRIMARY to "Delete Contact 2")))

            val batch = ContactsBatchOperation(client)
            addressBook.deleteRawContacts(null, null, batch)
            batch.commit()

            addressBook.countRawContacts(null, null) shouldBe 0
        } finally {
            TestAddressBook.remove(addressBook)
        }
    }

    @Test
    fun testDeleteRawContacts_filter() {
        val addressBook = TestAddressBook.create(client)
        try {
            val id1 = addressBook.addRawContact(Entity(contentValuesOf(RawContacts.DISPLAY_NAME_PRIMARY to "Delete Filter 1")))
            addressBook.addRawContact(Entity(contentValuesOf(RawContacts.DISPLAY_NAME_PRIMARY to "Delete Filter 2")))

            val batch = ContactsBatchOperation(client)
            addressBook.deleteRawContacts("${RawContacts._ID}=?", arrayOf(id1.toString()), batch)
            batch.commit()

            addressBook.countRawContacts(null, null) shouldBe 1
        } finally {
            TestAddressBook.remove(addressBook)
        }
    }


    @Test
    fun testSettings() {
        val addressBook = TestAddressBook.create(client)
        try {
            var values = ContentValues()
            values.put(ContactsContract.Settings.SHOULD_SYNC, false)
            values.put(ContactsContract.Settings.UNGROUPED_VISIBLE, false)
            addressBook.settings = values
            values = addressBook.settings
            values shouldMatchIgnoringExtraFields contentValuesOf(
                ContactsContract.Settings.SHOULD_SYNC to 0,
                ContactsContract.Settings.UNGROUPED_VISIBLE to 0
            )

            values = ContentValues()
            values.put(ContactsContract.Settings.SHOULD_SYNC, true)
            values.put(ContactsContract.Settings.UNGROUPED_VISIBLE, true)
            addressBook.settings = values
            values = addressBook.settings
            assertSoftly(values) {
                getAsInteger(ContactsContract.Settings.SHOULD_SYNC) shouldNotBe 0
                getAsInteger(ContactsContract.Settings.UNGROUPED_VISIBLE) shouldNotBe 0
            }
        } finally {
            TestAddressBook.remove(addressBook)
        }
    }

    @Test
    fun testSyncState() {
        val addressBook = TestAddressBook.create(client)
        try {
            addressBook.syncState = ByteArray(0)
            addressBook.syncState.shouldBeEmpty()

            val random = byteArrayOf(1, 2, 3, 4, 5)
            addressBook.syncState = random
            addressBook.syncState shouldBe random
        } finally {
            TestAddressBook.remove(addressBook)
        }
    }


    // setPhoto

    @Test
    fun testSetPhoto() {
        val addressBook = TestAddressBook.create(client)
        try {
            val rawContactId = addressBook.addRawContact(Entity(contentValuesOf(RawContacts.DISPLAY_NAME_PRIMARY to "Contact with photo")))
            val photo = TestUtils.resourceToByteArray("/large.jpg")

            addressBook.setPhoto(rawContactId, photo)

            // the photo is processed and often resized by the contacts provider
            val photo2 = addressBook.findContactById(rawContactId).getContact().photo!!
            // verify that the image is in JPEG format (some Samsung devices seem to save as PNG)
            val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(photo2, 0, photo2.size, options)
            options.outMimeType shouldBe "image/jpeg"
            // verify that contact is not dirty
            client.query(
                ContentUris.withAppendedId(RawContacts.CONTENT_URI, rawContactId),
                arrayOf(RawContacts.DIRTY),
                null, null, null
            )!!.use { cursor ->
                cursor.moveToNext() shouldBe true
                cursor.getInt(0) shouldBe 0
            }
        } finally {
            TestAddressBook.remove(addressBook)
        }
    }

    @Test
    fun testSetPhoto_Invalid() {
        val addressBook = TestAddressBook.create(client)
        try {
            val rawContactId = addressBook.addRawContact(Entity(contentValuesOf(RawContacts.DISPLAY_NAME_PRIMARY to "Contact with invalid photo")))

            addressBook.setPhoto(rawContactId, ByteArray(100) /* invalid photo */)

            // no exception; photo remains absent
            addressBook.findContactById(rawContactId).getContact().photo.shouldBeNull()
        } finally {
            TestAddressBook.remove(addressBook)
        }
    }

    @Test
    fun testSetPhoto_Null_DeletesPhoto() {
        val addressBook = TestAddressBook.create(client)
        try {
            val rawContactId = addressBook.addRawContact(Entity(contentValuesOf(RawContacts.DISPLAY_NAME_PRIMARY to "Contact photo delete")))
            // set a valid photo first
            addressBook.setPhoto(rawContactId, TestUtils.resourceToByteArray("/large.jpg"))
            addressBook.findContactById(rawContactId).getContact().photo.shouldNotBeNull()

            // now clear it
            addressBook.setPhoto(rawContactId, null)

            addressBook.findContactById(rawContactId).getContact().photo.shouldBeNull()
            // contact must not be dirty
            client.query(
                ContentUris.withAppendedId(RawContacts.CONTENT_URI, rawContactId),
                arrayOf(RawContacts.DIRTY),
                null, null, null
            )!!.use { cursor ->
                cursor.moveToNext() shouldBe true
                cursor.getInt(0) shouldBe 0
            }
        } finally {
            TestAddressBook.remove(addressBook)
        }
    }


    @Test
    fun testSetPhoto_ReadOnly_Update() {
        val addressBook = TestAddressBook.create(client)
        try {
            val rawContactId = addressBook.addRawContact(Entity(contentValuesOf(RawContacts.DISPLAY_NAME_PRIMARY to "Read-only photo contact")))
            // Set initial photo so that a photo data row exists.
            addressBook.setPhoto(rawContactId, TestUtils.resourceToByteArray("/large.jpg"))
            val photo1 = addressBook.findContactById(rawContactId).getContact().photo
            withClue("Initial photo should be set") { photo1.shouldNotBeNull() }
            // Mark address book as read-only: stamps IS_READ_ONLY=1 on the photo data row.
            addressBook.readOnly = true

            // Updating the photo on a read-only contact must still succeed.
            addressBook.setPhoto(rawContactId, TestUtils.resourceToByteArray("/small.jpg"))

            val photo2 = addressBook.findContactById(rawContactId).getContact().photo
            withClue("Photo should still be present after update") { photo2.shouldNotBeNull() }
            withClue("Photo should have been updated despite read-only flag") { photo2 shouldNotBe photo1 }
        } finally {
            TestAddressBook.remove(addressBook)
        }
    }


    // deleteGroupsWithoutMembers

    @Test
    fun testDeleteGroupsWithoutMembers_deletesEmpty() = runTest {
        val addressBook = TestAddressBook.create(client)
        try {
            addressBook.findOrCreateGroup("Empty Group")

            addressBook.deleteGroupsWithoutMembers()

            client.query(addressBook.groupsSyncUri(), arrayOf(Groups._ID), null, null, null)!!.use { cursor ->
                cursor.count shouldBe 0
            }
        } finally {
            TestAddressBook.remove(addressBook)
        }
    }

    @Test
    fun testDeleteGroupsWithoutMembers_keepsNonEmpty() = runTest {
        val addressBook = TestAddressBook.create(client)
        try {
            val groupId = addressBook.findOrCreateGroup("Group with member")
            val rawContactId = addressBook.addRawContact(Entity(contentValuesOf(RawContacts.DISPLAY_NAME_PRIMARY to "Member")))
            val batch = ContactsBatchOperation(client)
            addressBook.findContactById(rawContactId).addToGroup(batch, groupId)
            batch.commit()

            addressBook.deleteGroupsWithoutMembers()

            client.query(addressBook.groupsSyncUri(), arrayOf(Groups._ID), null, null, null)!!.use { cursor ->
                cursor.count shouldBe 1
            }
        } finally {
            TestAddressBook.remove(addressBook)
        }
    }

}
