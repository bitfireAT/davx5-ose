/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.storage.contacts

import android.Manifest
import android.content.ContentValues
import android.provider.ContactsContract
import android.util.Base64
import androidx.test.filters.MediumTest
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.rule.GrantPermissionRule
import at.bitfire.synctools.mapping.contacts.Contact
import at.bitfire.synctools.mapping.contacts.ContactReader
import at.bitfire.synctools.mapping.contacts.LabeledProperty
import at.bitfire.synctools.storage.LocalStorageClient
import at.bitfire.synctools.storage.LocalStorageException
import at.bitfire.synctools.vcard.VCardParser
import at.bitfire.synctools.vcard.property.XAbDate
import ezvcard.property.Birthday
import ezvcard.property.Email
import ezvcard.util.PartialDate
import io.kotest.assertions.assertSoftly
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.assertions.throwables.shouldThrowWithMessage
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.test.runTest
import org.junit.AfterClass
import org.junit.BeforeClass
import org.junit.ClassRule
import org.junit.Test
import java.io.FileNotFoundException
import java.io.StringReader
import java.time.LocalDate

class AndroidContactTest {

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


    @Test
    fun testAddAndReadContact() {
        val samplePhoto = Base64.decode("/9j/4AAQSkZJRgABAQEASABIAAD//gATQ3JlYXRlZCB3aXRoIEdJTVD/2wBDAAMCAgMCAgMDAwMEAwMEBQgFBQQEBQoHBwYIDAoMDAsKCwsNDhIQDQ4RDgsLEBYQERMUFRUVDA8XGBYUGBIUFRT/2wBDAQMEBAUEBQkFBQkUDQsNFBQUFBQUFBQUFBQUFBQUFBQUFBQUFBQUFBQUFBQUFBQUFBQUFBQUFBQUFBQUFBQUFBT/wgARCAAFAAUDAREAAhEBAxEB/8QAFAABAAAAAAAAAAAAAAAAAAAACP/EABQBAQAAAAAAAAAAAAAAAAAAAAD/2gAMAwEAAhADEAAAAVSf/8QAFBABAAAAAAAAAAAAAAAAAAAAAP/aAAgBAQABBQJ//8QAFBEBAAAAAAAAAAAAAAAAAAAAAP/aAAgBAwEBPwF//8QAFBEBAAAAAAAAAAAAAAAAAAAAAP/aAAgBAgEBPwF//8QAFBABAAAAAAAAAAAAAAAAAAAAAP/aAAgBAQAGPwJ//8QAFBABAAAAAAAAAAAAAAAAAAAAAP/aAAgBAQABPyF//9oADAMBAAIAAwAAABCf/8QAFBEBAAAAAAAAAAAAAAAAAAAAAP/aAAgBAwEBPxB//8QAFBEBAAAAAAAAAAAAAAAAAAAAAP/aAAgBAgEBPxB//8QAFBABAAAAAAAAAAAAAAAAAAAAAP/aAAgBAQABPxB//9k=", Base64.DEFAULT)
        val vcard = Contact()
        vcard.displayName = "Mya Contact"
        vcard.prefix = "Magª"
        vcard.givenName = "Mya"
        vcard.familyName = "Contact"
        vcard.suffix = "BSc"
        vcard.phoneticGivenName = "Först"
        vcard.phoneticMiddleName = "Mittelerde"
        vcard.phoneticFamilyName = "Fämilie"
        vcard.birthDay = Birthday(LocalDate.parse("1980-04-16"))
        vcard.customDates += LabeledProperty(XAbDate(PartialDate.parse("--0102")), "Custom Date")
        vcard.photo = samplePhoto
        val contact = AndroidContact(addressBook, vcard, null, null)

        contact.add()

        val contact2 = addressBook.findContactById(contact.id!!)
        try {
            val vcard2 = contact2.getContact()
            assertSoftly(vcard2) {
                displayName shouldBe vcard.displayName
                prefix shouldBe vcard.prefix
                givenName shouldBe vcard.givenName
                familyName shouldBe vcard.familyName
                suffix shouldBe vcard.suffix
                phoneticGivenName shouldBe vcard.phoneticGivenName
                phoneticMiddleName shouldBe vcard.phoneticMiddleName
                phoneticFamilyName shouldBe vcard.phoneticFamilyName
                birthDay shouldBe vcard.birthDay
                customDates.toArray() shouldBe vcard.customDates.toArray()
            }
            vcard.photo.shouldNotBeNull()
        } finally {
            contact2.delete()
        }
    }

    @Test
    fun testInvalidPREF() = runTest {
        val vCard = "BEGIN:VCARD\r\n" +
                "VERSION:4.0\r\n" +
                "FN:Test\r\n" +
                "TEL;CELL=;PREF=:+12345\r\n" +
                "EMAIL;PREF=invalid:test@example.com\r\n" +
                "END:VCARD\r\n"
        val contact = parseVCard(vCard)
        val dbContact = AndroidContact(addressBook, contact, null, null)

        dbContact.add()

        val dbContact2 = addressBook.findContactById(dbContact.id!!)
        try {
            val contact2 = dbContact2.getContact()
            assertSoftly(contact2) {
                displayName shouldBe "Test"
                phoneNumbers.first().property.text shouldBe "+12345"
                emails.first().property.value shouldBe "test@example.com"
            }
        } finally {
            dbContact2.delete()
        }
    }

    @Test
    @MediumTest
    fun testLargeTransactionManyRows() {
        val vcard = Contact()
        vcard.displayName = "Large Transaction (many rows)"
        for (i in 0 until 4000)
            vcard.emails += LabeledProperty(Email("test$i@example.com"))
        val contact = AndroidContact(addressBook, vcard, null, null)

        contact.add()

        val contact2 = addressBook.findContactById(contact.id!!)
        try {
            val vcard2 = contact2.getContact()
            vcard2.emails shouldHaveSize 4000
        } finally {
            contact2.delete()
        }
    }

    @Test
    fun testLargeTransactionSingleRow() {
        val vcard = Contact()
        vcard.displayName = "Large Transaction (one row which is too large)"
        // 1 MB eTag ... have fun
        val data = CharArray(1024*1024) { 'x' }
        val eTag = String(data)
        val contact = AndroidContact(addressBook, vcard, null, eTag)

        shouldThrowWithMessage<LocalStorageException>("Can't transfer data to content provider (too large data row can't be split)") {
            contact.add()
        }
    }

    @Test
    fun testGetContactNotFound() {
        val values = ContentValues()
        values.put(ContactsContract.RawContacts._ID, Long.MAX_VALUE)
        values.put(AddressContract.RawContactColumns.FILENAME, "nonexistent.vcf")
        values.put(AddressContract.RawContactColumns.ETAG, "etag")

        shouldThrow<FileNotFoundException> {
            AndroidContact(addressBook, values).getContact()
        }
    }


    private suspend fun parseVCard(vCardStr: String): Contact =
        ContactReader(VCardParser().parse(StringReader(vCardStr))!!).toContact()

}
