/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.mapping.contacts

import at.bitfire.synctools.mapping.contacts.Contact.Downloader
import at.bitfire.synctools.vcard.VCardParser
import at.bitfire.synctools.vcard.property.CustomType
import at.bitfire.synctools.vcard.property.XAbDate
import at.bitfire.synctools.vcard.property.XAbLabel
import at.bitfire.synctools.vcard.property.XAbRelatedNames
import at.bitfire.synctools.vcard.property.XAddressBookServerKind
import at.bitfire.synctools.vcard.property.XPhoneticFirstName
import at.bitfire.synctools.vcard.property.XPhoneticLastName
import at.bitfire.synctools.vcard.property.XPhoneticMiddleName
import at.bitfire.synctools.vcard.property.XSip
import ezvcard.VCard
import ezvcard.VCardVersion
import ezvcard.parameter.ImageType
import ezvcard.parameter.RelatedType
import ezvcard.parameter.SoundType
import ezvcard.property.Address
import ezvcard.property.Anniversary
import ezvcard.property.Birthday
import ezvcard.property.Categories
import ezvcard.property.FormattedName
import ezvcard.property.Impp
import ezvcard.property.Kind
import ezvcard.property.Label
import ezvcard.property.Logo
import ezvcard.property.Member
import ezvcard.property.Nickname
import ezvcard.property.Organization
import ezvcard.property.Photo
import ezvcard.property.ProductId
import ezvcard.property.RawProperty
import ezvcard.property.Related
import ezvcard.property.Revision
import ezvcard.property.SortString
import ezvcard.property.Sound
import ezvcard.property.StructuredName
import ezvcard.property.Telephone
import ezvcard.property.Uid
import ezvcard.property.Url
import ezvcard.util.PartialDate
import ezvcard.util.TelUri
import io.kotest.assertions.assertSoftly
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldBeSingle
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import kotlinx.coroutines.test.runTest
import org.junit.Test
import java.io.StringReader
import java.net.URI
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneOffset

class ContactReaderTest {

    // test specific fields

    @Test
    fun `fromVCard() with ADR sets address`() = runTest {
        val address = Address().apply {
            streetAddress = "Street 101"
            country = "XX"
        }
        val c = ContactReader.fromVCard(VCard().apply {
            addAddress(address)
        })
        c.addresses.first shouldBe LabeledProperty(address)
    }

    @Test
    fun `fromVCard() with orphaned LABEL in vCard3 ignores label`() = runTest {
        val c = ContactReader.fromVCard(VCard().apply {
            addOrphanedLabel(Label("Formatted Address"))
        })
        assertSoftly(c) {
            addresses.shouldBeEmpty()
            unknownProperties.shouldBeNull()
        }
    }



    @Test
    fun `fromVCard() with ANNIVERSARY sets anniversary`() = runTest {
        val instant = LocalDate.of(101, 6, 30)
        val c = ContactReader.fromVCard(VCard().apply {
            anniversary = Anniversary(instant)
        })
        c.anniversary shouldBe Anniversary(instant)
    }


    @Test
    fun `fromVCard() with BDAY date sets birthday`() = runTest {
        val instant = LocalDate.of(101, 6, 30)
        val c = ContactReader.fromVCard(VCard().apply {
            birthday = Birthday(instant)
        })
        c.birthDay shouldBe Birthday(instant)
    }

    @Test
    fun `fromVCard() with vCard3 BDAY with omit-year parameter sets partial date`() = runTest {
        val c = ContactReader.fromVCard(VCard().apply {
            birthday = Birthday(LocalDate.of(1900, 7, 30)).apply {
                addParameter(Contact.DATE_PARAMETER_OMIT_YEAR, "1900")
            }
        })
        c.birthDay shouldBe Birthday(PartialDate.parse("--0730"))
    }

    @Test
    fun `fromVCard() with vCard4 BDAY partial date sets birthday`() = runTest {
        val b = Birthday(PartialDate.parse("--0730"))
        val c = ContactReader.fromVCard(VCard().apply {
            birthday = b
        })
        c.birthDay shouldBe b
    }

    @Test
    fun `fromVCard() with vCard3 BDAY with offset sets OffsetDateTime`() = runTest {
        val vCard = "BEGIN:VCARD\r\n" +
            "VERSION:3.0\n\n" +
            "N:Doe;John;;;\n\n" +
            "FN:John Doe\n\n" +
            "BDAY:20010415T000000+0200\n\n" +
            "END:VCARD\n\n"
        val contact = ContactReader.fromVCard(VCardParser().parse(StringReader(vCard))!!)

        contact.birthDay.shouldNotBeNull().date shouldBe OffsetDateTime.of(2001, 4, 15, 0, 0, 0, 0, ZoneOffset.ofHours(2))
    }


    @Test
    fun `fromVCard() with CATEGORIES sets categories`() = runTest {
        val cat = Categories().apply {
            values.add("Cat1")
            values.add("Cat2")
        }
        val c = ContactReader.fromVCard(VCard().apply {
            addCategories(cat)
        })
        c.categories.toTypedArray() shouldBe arrayOf("Cat1", "Cat2")
    }


    @Test
    fun `fromVCard() with EMAIL sets email`() = runTest {
        val c = ContactReader.fromVCard(VCard().apply {
            addEmail("test@example.com")
        })
        c.emails.first.property.value shouldBe "test@example.com"
    }


    @Test
    fun `fromVCard() with FN sets display name`() = runTest {
        val c = ContactReader.fromVCard(VCard().apply {
            formattedName = FormattedName("Formatted Name")
        })
        c.displayName shouldBe "Formatted Name"
    }


    @Test
    fun `fromVCard() with XMPP IMPP sets IMPP`() = runTest {
        val c = ContactReader.fromVCard(VCard().apply {
            addImpp(Impp.xmpp("test@example.com"))
        })
        c.impps.first.property.uri shouldBe URI("xmpp:test@example.com")
    }

    @Test
    fun `fromVCard() with X-SIP sets sip IMPP`() = runTest {
        val c = ContactReader.fromVCard(VCard().apply {
            addProperty(XSip("test@example.com"))
        })
        c.impps.first.property.uri shouldBe URI("sip:test@example.com")
    }


    @Test
    fun `fromVCard() with KIND group sets group`() = runTest {
        val c = ContactReader.fromVCard(VCard().apply {
            kind = Kind.group()
        })
        c.group shouldBe true
    }

    @Test
    fun `fromVCard() with uppercase KIND GROUP sets group`() = runTest {
        val c = ContactReader.fromVCard(VCard().apply {
            kind = Kind("GROUP")
        })
        c.group shouldBe true
    }

    @Test
    fun `fromVCard() with KIND individual doesn't set group`() = runTest {
        val c = ContactReader.fromVCard(VCard().apply {
            kind = Kind.individual()
        })
        c.group shouldBe false
    }


    @Test
    fun `fromVCard() with LOGO URL keeps it as unknown property`() = runTest {
        val c = ContactReader.fromVCard(VCard(VCardVersion.V4_0).apply {
            addLogo(Logo("https://example.com/logo.png", ImageType.PNG))
        })
        c.unknownProperties shouldContain "LOGO;MEDIATYPE=image/png:https://example.com/logo.png"
    }

    @Test
    fun `fromVCard() with too large LOGO drops it`() = runTest {
        val c = ContactReader.fromVCard(VCard(VCardVersion.V4_0).apply {
            addLogo(Logo(ByteArray(ContactReader.MAX_BINARY_DATA_SIZE + 1), ImageType.PNG))
        })
        c.unknownProperties.shouldBeNull()
    }


    @Test
    fun `fromVCard() with MEMBER UID sets member`() = runTest {
        val c = ContactReader.fromVCard(VCard().apply {
            kind = Kind.group()
            members += Member("member1")
        })
        c.members.first() shouldBe "member1"
    }

    @Test
    fun `fromVCard() with empty MEMBER UID sets no member`() = runTest {
        val c = ContactReader.fromVCard(VCard().apply {
            kind = Kind.group()
            members += Member("")
        })
        c.members.shouldBeEmpty()
    }

    @Test
    fun `fromVCard() with MEMBER urn-uuid sets member UID`() = runTest {
        val c = ContactReader.fromVCard(VCard().apply {
            kind = Kind.group()
            members += Member("urn:uuid:be829cf2-4244-42f8-bd4c-ab39b4b5fcd3")
        })
        c.members.first() shouldBe "be829cf2-4244-42f8-bd4c-ab39b4b5fcd3"
    }

    @Test
    fun `fromVCard() with empty MEMBER urn-uuid sets no member`() = runTest {
        val c = ContactReader.fromVCard(VCard().apply {
            kind = Kind.group()
            members += Member("urn:uuid:")
        })
        c.members.shouldBeEmpty()
    }


    @Test
    fun `fromVCard() with N sets name parts`() = runTest {
        val c = ContactReader.fromVCard(VCard().apply {
            structuredName = StructuredName().apply {
                prefixes.add("P1.")
                prefixes.add("P2.")
                given = "Given"
                additionalNames.add("Middle1")
                additionalNames.add("Middle2")
                family = "Family"
                suffixes.add("S1")
                suffixes.add("S2")
            }
        })
        assertSoftly(c) {
            prefix shouldBe "P1. P2."
            givenName shouldBe "Given"
            middleName shouldBe "Middle1 Middle2"
            familyName shouldBe "Family"
            suffix shouldBe "S1 S2"
        }
    }


    @Test
    fun `fromVCard() with NICKNAME sets nickname`() = runTest {
        val nick = Nickname().apply {
            values.add("Nick1")
            values.add("Nick2")
        }
        val c = ContactReader.fromVCard(VCard().apply {
            addNickname(nick)
        })
        c.nickName?.property shouldBe nick
    }


    @Test
    fun `fromVCard() with multiple NOTEs joins notes`() = runTest {
        val c = ContactReader.fromVCard(VCard().apply {
            addNote("Note 1")
            addNote("Note 2")
        })
        c.note shouldBe "Note 1\n\n\nNote 2"
    }


    @Test
    fun `fromVCard() with ORG sets organization`() = runTest {
        val org = Organization().apply {
            values.add("Org")
            values.add("Dept")
        }
        val c = ContactReader.fromVCard(VCard().apply {
            organization = org
        })
        c.organization shouldBe org
    }


    @Test
    fun `fromVCard() with PRODID doesn't keep it as unknown property`() = runTest {
        val c = ContactReader.fromVCard(VCard().apply {
            productId = ProductId("Test")
        })
        c.unknownProperties.shouldBeNull()
    }


    @Test
    fun `fromVCard() with RELATED URI sets relation`() = runTest {
        val rel = Related.email("112@example.com")
        rel.types.add(RelatedType.EMERGENCY)
        val c = ContactReader.fromVCard(VCard().apply {
            addRelated(rel)
        })
        c.relations.first shouldBe rel
    }

    @Test
    fun `fromVCard() with RELATED text sets relation`() = runTest {
        val rel = Related().apply {
            text = "My Best Friend"
            types.add(RelatedType.FRIEND)
        }
        val c = ContactReader.fromVCard(VCard().apply {
            addRelated(rel)
        })
        c.relations.first shouldBe rel
    }


    @Test
    fun `fromVCard() with REV doesn't keep it as unknown property`() = runTest {
        val c = ContactReader.fromVCard(VCard().apply {
            revision = Revision.now()
        })
        c.unknownProperties.shouldBeNull()
    }

    @Test
    fun `fromVCard() with invalid REV doesn't keep it as unknown property`() = runTest {
        val c = ContactReader.fromVCard(VCard().apply {
            addExtendedProperty("REV", "+invalid-format!")
        })
        c.unknownProperties.shouldBeNull()
    }


    @Test
    fun `fromVCard() with ROLE sets job description`() = runTest {
        val c = ContactReader.fromVCard(VCard().apply {
            addRole("Job Description")
        })
        c.jobDescription shouldBe "Job Description"
    }


    @Test
    fun `fromVCard() with SORT-STRING doesn't keep it as unknown property`() = runTest {
        val c = ContactReader.fromVCard(VCard(VCardVersion.V3_0).apply {
            sortString = SortString("Harten")
        })
        c.unknownProperties.shouldBeNull()
    }


    @Test
    fun `fromVCard() with SOURCE doesn't keep it as unknown property`() = runTest {
        val c = ContactReader.fromVCard(VCard(VCardVersion.V3_0).apply {
            addSource("https://example.com/sample.vcf")
        })
        c.unknownProperties.shouldBeNull()
    }


    @Test
    fun `fromVCard() with SOUND URL keeps it as unknown property`() = runTest {
        val c = ContactReader.fromVCard(VCard(VCardVersion.V4_0).apply {
            addSound(Sound("https://example.com/ding.wav", SoundType.WAV))
        })
        c.unknownProperties shouldContain "SOUND;MEDIATYPE=audio/wav:https://example.com/ding.wav"
    }

    @Test
    fun `fromVCard() with too large SOUND drops it`() = runTest {
        val c = ContactReader.fromVCard(VCard(VCardVersion.V4_0).apply {
            addSound(Sound(ByteArray(ContactReader.MAX_BINARY_DATA_SIZE + 1), SoundType.WAV))
        })
        c.unknownProperties.shouldBeNull()
    }


    @Test
    fun `fromVCard() with TEL text and URI sets phone numbers`() = runTest {
        val c = ContactReader.fromVCard(VCard().apply {
            // number of type TEXT
            addTelephoneNumber("+1 555 12345")
            // number of type URI
            addTelephoneNumber(Telephone(TelUri.parse("tel:123")))
        })
        assertSoftly(c) {
            phoneNumbers[0].property.text shouldBe "+1 555 12345"
            phoneNumbers[1].property.uri.number shouldBe "123"
        }
    }


    @Test
    fun `fromVCard() with TITLE sets job title`() = runTest {
        val c = ContactReader.fromVCard(VCard().apply {
            addTitle("Job Title")
        })
        c.jobTitle shouldBe "Job Title"
    }


    @Test
    fun `fromVCard() with UID sets UID`() = runTest {
        val c = ContactReader.fromVCard(VCard().apply {
            uid = Uid("12345")
        })
        c.uid shouldBe "12345"
    }


    @Test
    fun `fromVCard() with unknown property in vCard3 keeps it`() = runTest {
        val c = ContactReader.fromVCard(VCard(VCardVersion.V3_0).apply {
            addProperty(RawProperty("FUTURE-PROPERTY", "12345"))
        })
        c.unknownProperties shouldBe "BEGIN:VCARD\r\n" +
                "VERSION:3.0\r\n" +
                "FUTURE-PROPERTY:12345\r\n" +
                "END:VCARD\r\n"
    }

    @Test
    fun `fromVCard() with unknown property in vCard4 keeps it`() = runTest {
        val c = ContactReader.fromVCard(VCard(VCardVersion.V4_0).apply {
            addProperty(RawProperty("FUTURE-PROPERTY", "12345"))
        })
        c.unknownProperties shouldBe "BEGIN:VCARD\r\n" +
                "VERSION:4.0\r\n" +
                "FUTURE-PROPERTY:12345\r\n" +
                "END:VCARD\r\n"
    }


    @Test
    fun `fromVCard() with URL sets URL`() = runTest {
        val c = ContactReader.fromVCard(VCard().apply {
            urls += Url("https://example.com")
        })
        c.urls.first.property.value shouldBe "https://example.com"
    }


    @Test
    fun `fromVCard() with X-ABDATE without label sets custom date`() = runTest {
        val date = LocalDate.of(101, 6, 30)
        val c = ContactReader.fromVCard(VCard().apply {
            addProperty(XAbDate(date))
        })
        c.customDates.first shouldBe LabeledProperty(XAbDate(date))
    }

    @Test
    fun `fromVCard() with X-ABDATE with Apple anniversary label sets anniversary`() = runTest {
        val date = LocalDate.of(101, 6, 30)
        val c = ContactReader.fromVCard(VCard().apply {
            addProperty(XAbDate(date).apply { group = "test1" })
            addProperty(XAbLabel(XAbLabel.APPLE_ANNIVERSARY).apply { group = "test1" })
        })
        assertSoftly(c) {
            customDates.shouldBeEmpty()
            anniversary shouldBe Anniversary(date)
        }
    }

    @Test
    fun `fromVCard() with X-ABDATE with Apple other label sets custom date without label`() = runTest {
        val date = LocalDate.of(101, 6, 30)
        val c = ContactReader.fromVCard(VCard().apply {
            addProperty(XAbDate(date).apply { group = "test1" })
            addProperty(XAbLabel(XAbLabel.APPLE_OTHER).apply { group = "test1" })
        })
        assertSoftly(c.customDates.first) {
            property.date shouldBe date
            label.shouldBeNull()
        }
    }

    @Test
    fun `fromVCard() with X-ABDATE with custom label sets custom date with label`() = runTest {
        val date = LocalDate.of(101, 6, 30)
        val c = ContactReader.fromVCard(VCard().apply {
            addProperty(XAbDate(date).apply { group = "test1" })
            addProperty(XAbLabel("Test 1").apply { group = "test1" })
        })
        assertSoftly(c.customDates.first) {
            property.date shouldBe date
            label shouldBe "Test 1"
        }
    }


    @Test
    fun `fromVCard() with X-ABRELATEDNAMES with Apple sister label sets SIBLING and SISTER types`() = runTest {
        val c = ContactReader.fromVCard(VCard().apply {
            addProperty(XAbRelatedNames("My Sis").apply { group = "item1" })
            addProperty(XAbLabel(XAbRelatedNames.APPLE_SISTER).apply { group = "item1" })
        })
        assertSoftly(c.relations.first) {
            text shouldBe "My Sis"
            types shouldContain RelatedType.SIBLING
            types shouldContain CustomType.Related.SISTER
        }
    }

    @Test
    fun `fromVCard() with X-ABRELATEDNAMES with custom label sets custom type`() = runTest {
        val c = ContactReader.fromVCard(VCard().apply {
            addProperty(XAbRelatedNames("Someone Other").apply { group = "item1" })
            addProperty(XAbLabel("Someone").apply { group = "item1" })
        })
        assertSoftly(c.relations.first) {
            text shouldBe "Someone Other"
            types.shouldBeSingle() shouldBe RelatedType.get("someone")
        }

    }

    @Test
    fun `fromVCard() with X-ABRELATEDNAMES with acquaintance label sets ACQUAINTANCE type`() = runTest {
        val c = ContactReader.fromVCard(VCard().apply {
            addProperty(XAbRelatedNames("Someone Other").apply { group = "item1" })
            addProperty(XAbLabel(RelatedType.ACQUAINTANCE.value).apply { group = "item1" })
        })
        assertSoftly(c.relations.shouldBeSingle()) {
            text shouldBe "Someone Other"
            types shouldContain RelatedType.ACQUAINTANCE
        }
    }

    @Test
    fun `fromVCard() with X-ABRELATEDNAMES with two comma-separated labels sets two types`() = runTest {
        val c = ContactReader.fromVCard(VCard().apply {
            addProperty(XAbRelatedNames("Someone Other").apply { group = "item1" })
            addProperty(XAbLabel("dog, cat").apply { group = "item1" })
        })
        assertSoftly(c.relations.first) {
            text shouldBe "Someone Other"
            types.shouldContainExactlyInAnyOrder(RelatedType.get("cat"), RelatedType.get("dog"))

        }
    }


    @Test
    fun `fromVCard() with X-ADDRESSBOOKSERVER-KIND group sets group`() = runTest {
        val c = ContactReader.fromVCard(VCard().apply {
            addProperty(XAddressBookServerKind(Kind.GROUP))
        })
        c.group shouldBe true
    }

    @Test
    fun `fromVCard() with X-ADDRESSBOOKSERVER-KIND individual doesn't set group`() = runTest {
        val c = ContactReader.fromVCard(VCard().apply {
            addProperty(XAddressBookServerKind(Kind.INDIVIDUAL))
        })
        c.group shouldBe false
    }


    @Test
    fun `fromVCard() with X-PHONETIC properties sets phonetic names`() = runTest {
        val c = ContactReader.fromVCard(VCard().apply {
            addProperty(XPhoneticFirstName("First"))
            addProperty(XPhoneticMiddleName("Middle"))
            addProperty(XPhoneticLastName("Last"))
        })
        assertSoftly(c) {
            phoneticGivenName shouldBe "First"
            phoneticMiddleName shouldBe "Middle"
            phoneticFamilyName shouldBe "Last"
        }
    }


    // test helper methods

    @Test
    fun `checkPartialDate() with date without omit-year parameter keeps date`() {
        val date = LocalDate.of(101, 6, 30)
        val withDate = Anniversary(date)
        ContactReader.checkPartialDate(withDate)
        withDate.date shouldBe date
        withDate.partialDate.shouldBeNull()
    }

    @Test
    fun `checkPartialDate() with date and non-matching omit-year parameter keeps date`() {
        val date = LocalDate.of(10, 6, 30)
        val withDate = Anniversary(date).apply {
            addParameter(Contact.DATE_PARAMETER_OMIT_YEAR, "2010")
        }
        ContactReader.checkPartialDate(withDate)
        withDate.date shouldBe date
        withDate.partialDate.shouldBeNull()
        withDate.parameters.size() shouldBe 0     // the year didn't match; we don't need the omit-year parameter anymore
    }

    @Test
    fun `checkPartialDate() with date and matching omit-year parameter converts to partial date`() {
        val date = LocalDate.of(2010, 7, 30)
        val withDate = Anniversary(date).apply {
            addParameter(Contact.DATE_PARAMETER_OMIT_YEAR, "2010")
        }
        ContactReader.checkPartialDate(withDate)
        withDate.date.shouldBeNull()
        withDate.partialDate shouldBe PartialDate.parse("--0730")
        withDate.parameters.size() shouldBe 0
    }

    @Test
    fun `checkPartialDate() with partial date keeps partial date`() {
        val partialDate = PartialDate.parse("--0730")
        val withDate = Anniversary(partialDate)
        ContactReader.checkPartialDate(withDate)
        withDate.date.shouldBeNull()
        withDate.partialDate shouldBe partialDate
    }


    @Test
    fun `findAndRemoveLabel() without label returns null`() {
        val c = ContactReader(VCard())
        c.findAndRemoveLabel("item1").shouldBeNull()
    }

    @Test
    fun `findAndRemoveLabel() with label returns and removes label`() {
        val vCard = VCard().apply {
            addProperty(XAbLabel("Test Label").apply { group = "item1" })
        }
        val c = ContactReader(vCard)
        vCard.getProperty(XAbLabel::class.java).value shouldBe "Test Label"
        c.findAndRemoveLabel("item1") shouldBe "Test Label"
        vCard.getProperty(XAbLabel::class.java).shouldBeNull()
    }

    @Test
    fun `findAndRemoveLabel() with empty label returns null and removes label`() {
        val vCard = VCard().apply {
            addProperty(XAbLabel("").apply { group = "item1" })
        }
        val c = ContactReader(vCard)
        vCard.getProperty(XAbLabel::class.java).value shouldBe ""
        c.findAndRemoveLabel("item1").shouldBeNull()
        vCard.getProperty(XAbLabel::class.java).shouldBeNull()
    }

    @Test
    fun `findAndRemoveLabel() with label in other group returns null`() {
        val vCard = VCard().apply {
            addProperty(XAbLabel("Test Label").apply { group = "item1" })
        }
        val c = ContactReader(vCard)
        vCard.getProperty(XAbLabel::class.java).value shouldBe "Test Label"
        c.findAndRemoveLabel("item2").shouldBeNull()
        vCard.getProperty(XAbLabel::class.java).value shouldBe "Test Label"
    }


    @Test
    fun `fromVCard() with binary PHOTO sets photo`() = runTest {
        val sample = ByteArray(128)
        ContactReader.fromVCard(VCard().apply {
            addPhoto(Photo(sample, ImageType.JPEG))
        }).photo shouldBe sample
    }

    @Test
    fun `fromVCard() with PHOTO URL downloads photo`() = runTest {
        val sample = ByteArray(128)
        val sampleUrl = "http://example.com/photo.jpg"
        val downloader = object: Downloader {
            override suspend fun download(url: String, accepts: String): ByteArray? {
                return if (url == sampleUrl && accepts == "image/*")
                    sample
                else
                    null
            }
        }
        ContactReader.fromVCard(VCard().apply {
            addPhoto(Photo(sampleUrl, ImageType.JPEG))
        }, downloader).photo shouldBe sample
    }


    @Test
    fun `uriToUid() strips urn-uuid prefix and returns null for empty UID`() {
        ContactReader.uriToUid("uid") shouldBe "uid"
        ContactReader.uriToUid("urn:uid") shouldBe "urn:uid"
        ContactReader.uriToUid("urn:uuid:12345") shouldBe "12345"
        ContactReader.uriToUid("").shouldBeNull()
        ContactReader.uriToUid("urn:uuid:").shouldBeNull()
    }

}