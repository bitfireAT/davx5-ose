/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.mapping.contacts.handler

import android.Manifest
import android.content.ContentUris
import android.content.ContentValues
import android.provider.ContactsContract
import android.provider.ContactsContract.CommonDataKinds.Photo
import android.provider.ContactsContract.RawContacts
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.rule.GrantPermissionRule
import at.bitfire.synctools.mapping.contacts.Contact
import at.bitfire.synctools.mapping.contacts.TestUtils
import at.bitfire.synctools.storage.LocalStorageClient
import at.bitfire.synctools.storage.contacts.AndroidAddressBook
import at.bitfire.synctools.storage.contacts.AndroidContact
import at.bitfire.synctools.storage.contacts.TestAddressBook
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.mockk.mockk
import org.junit.AfterClass
import org.junit.BeforeClass
import org.junit.ClassRule
import org.junit.Test

class PhotoHandlerTest {

    companion object {
        @JvmField
        @ClassRule
        val permissionRule = GrantPermissionRule.grant(Manifest.permission.READ_CONTACTS, Manifest.permission.WRITE_CONTACTS)!!

        val testContext = InstrumentationRegistry.getInstrumentation().context
        private lateinit var client: LocalStorageClient
        private lateinit var addressBook: AndroidAddressBook

        @BeforeClass
        @JvmStatic
        fun connect() {
            val provider = testContext.contentResolver.acquireContentProviderClient(ContactsContract.AUTHORITY)!!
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


    @Test
    fun testConvertToJpeg_Invalid() {
        val blob = ByteArray(1024) { it.toByte() }
        PhotoHandler.convertToJpeg(blob, 75).shouldBeNull()
    }

    @Test
    fun testConvertToJpeg_Jpeg() {
        val blob = TestUtils.resourceToByteArray("/small.jpg")
        PhotoHandler.convertToJpeg(blob, 75) shouldBe blob
    }

    @Test
    fun testConvertToJpeg_Png() {
        val blob = TestUtils.resourceToByteArray("/small.png")
        PhotoHandler.convertToJpeg(blob, 75) shouldNotBe blob
    }


    @Test
    fun testPhoto_Empty() {
        val client = mockk<LocalStorageClient>(relaxed = true)
        val contact = Contact()
        PhotoHandler(client).handle(ContentValues().apply {
            putNull(Photo.PHOTO)
        }, contact)
        contact.photo.shouldBeNull()
    }

    @Test
    fun testPhoto_Blob() {
        val client = mockk<LocalStorageClient>(relaxed = true)
        val blob = TestUtils.resourceToByteArray("/small.jpg")
        val contact = Contact()
        PhotoHandler(client).handle(ContentValues().apply {
            put(Photo.PHOTO, blob)
        }, contact)
        contact.photo shouldBe blob
    }

    @Test
    fun testPhoto_FileId() {
        val contact = Contact().apply {
            displayName = "Contact with photo"
            photo = TestUtils.resourceToByteArray("/large.jpg")
        }
        val androidContact = AndroidContact(addressBook, contact, null, null)
        val rawContactId = ContentUris.parseId(androidContact.add())

        val dataUri = ContentUris.withAppendedId(RawContacts.CONTENT_URI, rawContactId).buildUpon()
            .appendPath(RawContacts.Data.CONTENT_DIRECTORY)
            .build()
        val thumbnail = client.query(dataUri, arrayOf(Photo.PHOTO_FILE_ID, Photo.PHOTO),
            "${RawContacts.Data.MIMETYPE}=?", arrayOf(Photo.CONTENT_ITEM_TYPE),
            null
        )!!.use { cursor ->
            cursor.moveToNext() shouldBe true

            val fileId = cursor.getLong(0)
            fileId.shouldNotBeNull()

            cursor.getBlob(1).shouldNotBeNull()
        }

        val contact2 = addressBook.findContactById(rawContactId)
        // now PhotoHandler handles the PHOTO_FILE_ID
        val photo2 = contact2.getContact().photo
        photo2.shouldNotBeNull()
        // make sure PhotoHandler didn't just return the thumbnail blob
        photo2 shouldNotBe thumbnail
    }

}
