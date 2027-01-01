/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.mapping.contacts

import at.bitfire.synctools.vcard.VCardParser
import at.bitfire.synctools.vcard.property.CustomType
import ezvcard.VCardVersion
import ezvcard.parameter.AddressType
import ezvcard.parameter.EmailType
import ezvcard.parameter.ImppType
import ezvcard.parameter.RelatedType
import ezvcard.parameter.TelephoneType
import ezvcard.property.Birthday
import ezvcard.property.Email
import ezvcard.util.PartialDate
import io.kotest.assertions.assertSoftly
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.collections.shouldNotContain
import io.kotest.matchers.ints.shouldBeLessThan
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.test.runTest
import org.junit.Test
import java.io.InputStreamReader
import java.io.Reader
import java.io.StringReader
import java.io.StringWriter
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.util.LinkedList

class ContactTest {

    private suspend fun parseVCard(reader: Reader): Contact {
        val vCard = VCardParser().parse(reader)!!
        return ContactReader.fromVCard(vCard)
    }

    private suspend fun parseContact(fname: String): Contact =
        javaClass.classLoader!!.getResourceAsStream(fname).use { stream ->
            parseVCard(InputStreamReader(stream, Charsets.UTF_8))
        }

    private suspend fun regenerate(c: Contact, vCardVersion: VCardVersion): Contact {
        val writer = StringWriter()
        ContactWriter(c, vCardVersion, testProductId).writeVCard(writer)
        val vCard = writer.toString()

        return parseVCard(StringReader(vCard))
    }


    @Test
    fun `toString() truncates large fields`() {
        val c = Contact(
            displayName = "Test",
            members = mutableSetOf("1", "2", "3"),
            emails = LinkedList(listOf(LabeledProperty(Email("test@example.com")))),
            note = "Some Text\n".repeat(1000),
            photo = ByteArray(10*1024*1024) { 'A'.code.toByte() },  // 10 MB
            unknownProperties = "UNKNOWN:Property\n".repeat(1000)
        )

        val result = c.toString()

        result.length shouldBeLessThan 4500   // 2000 note + 2000 unknown properties + rest
    }


    @Test
    fun `VCard3 fields are kept when regenerating as VCard3`() = runTest {
        val parsed = parseContact("allfields-vcard3.vcf")

        val c = regenerate(parsed, VCardVersion.V3_0)

        // UID
        c.uid shouldBe "mostfields1@at.bitfire.vcard4android"

        // FN
        c.displayName shouldBe "Ämi Display"

        // N
        assertSoftly(c) {
            givenName shouldBe "Firstname"
            middleName shouldBe "Middlename1 Middlename2"
            familyName shouldBe "Lastname"
            phoneticGivenName shouldBe "Förstnehm"
            phoneticMiddleName shouldBe "Mittelnehm"
            phoneticFamilyName shouldBe "Laastnehm"
        }

        // TEL
        c.phoneNumbers.size shouldBe 2
        assertSoftly(c.phoneNumbers.first()) {
            label shouldBe "Useless"
            property.types shouldContain TelephoneType.VOICE
            property.types shouldContain TelephoneType.HOME
            property.types shouldContain TelephoneType.PREF
            property.pref.shouldBeNull()
            property.text shouldBe "+49 1234 56788"
        }
        assertSoftly(c.phoneNumbers[1]) {
            label.shouldBeNull()
            property.types shouldContain TelephoneType.FAX
            property.text shouldBe "+1-800-MYFAX"
        }

        // EMAIL
        c.emails.size shouldBe 2
        assertSoftly(c.emails.first()) {
            label.shouldBeNull()
            property.types shouldContain EmailType.HOME
            property.types shouldContain EmailType.PREF
            property.pref.shouldBeNull()
            property.value shouldBe "private@example.com"
        }
        assertSoftly(c.emails[1]) {
            label shouldBe "@work"
            property.types shouldContain EmailType.WORK
            property.value shouldBe "work@example.com"
        }

        // ORG, TITLE, ROLE
        c.organization.shouldNotBeNull().values shouldContainExactly listOf("ABC, Inc.", "North American Division", "Marketing")
        c.jobTitle shouldBe "Director, Research and Development"
        c.jobDescription shouldBe "Programmer"

        // IMPP
        c.impps.size shouldBe 3
        assertSoftly(c.impps.first()) {
            label shouldBe "MyIM"
            property.types shouldContain ImppType.PERSONAL
            property.types shouldContain ImppType.MOBILE
            property.types shouldContain ImppType.PREF
            property.pref.shouldBeNull()
            property.protocol shouldBe "myIM"
            property.handle shouldBe "anonymous@example.com"
        }
        assertSoftly(c.impps[1]) {
            label.shouldBeNull()
            property.types shouldContain ImppType.BUSINESS
            property.protocol shouldBe "skype"
            property.handle shouldBe "echo@example.com"
        }
        assertSoftly(c.impps[2]) {
            label.shouldBeNull()
            property.protocol shouldBe "sip"
            property.handle shouldBe "mysip@example.com"
        }

        // NICKNAME
        c.nickName.shouldNotBeNull().property.values shouldContainExactly listOf("Nick1", "Nick2")

        // ADR
        c.addresses.size shouldBe 2
        assertSoftly(c.addresses.first()) {
            label.shouldBeNull()
            property.types shouldContain AddressType.WORK
            property.types shouldContain AddressType.POSTAL
            property.types shouldContain AddressType.PARCEL
            property.types shouldContain AddressType.PREF
            property.pref.shouldBeNull()
            property.poBox.shouldBeNull()
            property.extendedAddress.shouldBeNull()
            property.streetAddress shouldBe "6544 Battleford Drive"
            property.locality shouldBe "Raleigh"
            property.region shouldBe "NC"
            property.postalCode shouldBe "27613-3502"
            property.country shouldBe "U.S.A."
        }
        assertSoftly(c.addresses[1]) {
            label shouldBe "Monkey Tree"
            property.types shouldContain AddressType.WORK
            property.poBox shouldBe "Postfach 314"
            property.extendedAddress shouldBe "vorne hinten"
            property.streetAddress shouldBe "Teststraße 22"
            property.locality shouldBe "Mönchspfaffingen"
            property.region.shouldBeNull()
            property.postalCode shouldBe "4043"
            property.country shouldBe "Klöster-Reich"
        }
        c.unknownProperties shouldBe "BEGIN:VCARD\r\n" +
                "VERSION:3.0\r\n" +
                "X-TEST;A=B:Value\r\n" +
                "END:VCARD\r\n"

        // NOTE
        val ln = System.lineSeparator()
        c.note shouldBe "This fax number is operational 0800 to 1715 EST, Mon-Fri.${ln}${ln}${ln}Second note"

        // CATEGORIES
        c.categories shouldContainExactly listOf("A", "B'C")

        // URL
        c.urls.size shouldBe 2
        c.urls.map { url ->
            Triple(url.property.value, url.property.type, url.label)
        } shouldContainExactlyInAnyOrder listOf(
            Triple("https://www.davx5.com/", null, null),
            Triple("http://www.swbyps.restaurant.french/~chezchic.html", CustomType.Url.TYPE_BLOG, "blog")
        )

        // BDAY
        c.birthDay.shouldNotBeNull().date shouldBe OffsetDateTime.of(1996, 4, 15, 20, 12, 43, 0, ZoneOffset.ofHours(4))
        // ANNIVERSARY
        c.anniversary.shouldNotBeNull().date shouldBe LocalDate.of(2014, 8, 12)
        // X-ABDATE
        c.customDates.size shouldBe 1
        assertSoftly(c.customDates.first()) {
            label shouldBe "Custom Date"
            property.date shouldBe LocalDate.of(2021, 7, 29)
        }

        // RELATED
        c.relations.size shouldBe 2
        assertSoftly(c.relations.first()) {
            types shouldContain RelatedType.CO_WORKER
            types shouldContain RelatedType.CRUSH
            text shouldBe "Ägidius"
        }
        assertSoftly(c.relations[1]) {
            types shouldContain RelatedType.PARENT
            text shouldBe "muuum@example.com"
        }

        // PHOTO
        javaClass.classLoader!!.getResourceAsStream("lol.jpg").use { photo ->
            c.photo.shouldNotBeNull().toList() shouldContainExactly photo.readBytes().toList()
        }
    }

    @Test
    fun `VCard3 fields are adapted when regenerating as VCard4`() = runTest {
        val parsed = parseContact("allfields-vcard3.vcf")

        val c = regenerate(parsed, VCardVersion.V4_0)

        // let's check only things that should be different when VCard 4.0 is generated
        assertSoftly(c.phoneNumbers.first().property) {
            types.shouldNotContain(TelephoneType.PREF)
            pref.shouldNotBeNull()
        }
        assertSoftly(c.emails.first().property) {
            types.shouldNotContain(EmailType.PREF)
            pref.shouldNotBeNull()
        }
        assertSoftly(c.impps.first().property) {
            types.shouldNotContain(ImppType.PREF)
            pref.shouldNotBeNull()
        }
        assertSoftly(c.addresses.first().property) {
            types.shouldNotContain(AddressType.PREF)
            pref.shouldNotBeNull()
        }
    }

    @Test
    fun `VCard4 fields are adapted when regenerating as VCard3`() = runTest {
        val parsed = parseContact("vcard4.vcf")

        val c = regenerate(parsed, VCardVersion.V3_0)

        c.birthDay shouldBe Birthday(PartialDate.parse("--04-16"))
    }

    @Test
    fun `VCard4 fields are kept when regenerating as VCard4`() = runTest {
        val parsed = parseContact("vcard4.vcf")

        val c = regenerate(parsed, VCardVersion.V4_0)

        c.birthDay shouldBe Birthday(PartialDate.parse("--04-16"))
    }


    @Test
    fun `strange REV is dropped`() = runTest {
        val c = parseContact("strange-rev.vcf")

        c.unknownProperties.shouldBeNull()
    }

}
