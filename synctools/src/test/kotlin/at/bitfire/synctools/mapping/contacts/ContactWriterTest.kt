/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.mapping.contacts

import at.bitfire.synctools.vcard.property.CustomType
import at.bitfire.synctools.vcard.property.XAbDate
import at.bitfire.synctools.vcard.property.XAbLabel
import at.bitfire.synctools.vcard.property.XAbRelatedNames
import at.bitfire.synctools.vcard.property.XAddressBookServerKind
import at.bitfire.synctools.vcard.property.XAddressBookServerMember
import at.bitfire.synctools.vcard.property.XPhoneticFirstName
import at.bitfire.synctools.vcard.property.XPhoneticLastName
import at.bitfire.synctools.vcard.property.XPhoneticMiddleName
import ezvcard.VCard
import ezvcard.VCardVersion
import ezvcard.parameter.ImageType
import ezvcard.parameter.RelatedType
import ezvcard.property.Address
import ezvcard.property.Anniversary
import ezvcard.property.Birthday
import ezvcard.property.Email
import ezvcard.property.Impp
import ezvcard.property.Kind
import ezvcard.property.Nickname
import ezvcard.property.Organization
import ezvcard.property.Photo
import ezvcard.property.Related
import ezvcard.property.StructuredName
import ezvcard.property.Telephone
import ezvcard.property.Url
import ezvcard.util.PartialDate
import io.kotest.assertions.assertSoftly
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import org.junit.Test
import java.io.StringWriter
import java.net.URI
import java.time.LocalDate

class ContactWriterTest {

    @Test
    fun `vCard sets PRODID`() {
        val vCard = generate { }
        vCard.productId.value shouldBe testProductId
    }


    // test specific fields

    @Test
    fun `address is written as ADR`() {
        val address = Address().apply {
            streetAddress = "Test Street"
            country = "XX"
        }
        val vCard = generate {
            addresses.add(LabeledProperty(address))
        }
        vCard.addresses.first() shouldBe address
    }

    @Test
    fun `ADR label uses caret encoding`() {
        val address = Address()
        address.label = "My \"Label\"\nLine 2"
        address.streetAddress = "Street \"Address\""
        val contact = Contact()
        contact.addresses += LabeledProperty(address)

        /* label-param = "LABEL=" param-value
         * param-values must not contain DQUOTE and should be encoded as defined in RFC 6868
         *
         * ADR-value = ADR-component-pobox ";" ADR-component-ext ";"
         *             ADR-component-street ";" ADR-component-locality ";"
         *             ADR-component-region ";" ADR-component-code ";"
         *             ADR-component-country
         * ADR-component-pobox    = list-component
         *
         * list-component = component *("," component)
         * component = "\\" / "\," / "\;" / "\n" / WSP / NON-ASCII / %x21-2B / %x2D-3A / %x3C-5B / %x5D-7E
         *
         * So, ADR value components may contain DQUOTE (0x22) and don't have to be encoded as defined in RFC 6868 */

        val writer = StringWriter()
        ContactWriter(contact, VCardVersion.V4_0, testProductId).writeVCard(writer)
        writer.toString() shouldContain "ADR;LABEL=My ^'Label^'\\nLine 2:;;Street \"Address\";;;;"
    }


    @Test
    fun `anniversary in vCard3 is written as X-ABDATE`() {
        val date = LocalDate.of(121, 6, 30)
        val vCard = generate(version = VCardVersion.V3_0) {
            anniversary = Anniversary(date)
        }
        vCard.anniversary.shouldBeNull()
        vCard.getProperty(XAbDate::class.java).date shouldBe date
    }

    @Test
    fun `anniversary in vCard4 is written as ANNIVERSARY`() {
        val ann = Anniversary(LocalDate.of(121, 6, 30))
        val vCard = generate(version = VCardVersion.V4_0) {
            anniversary = ann
        }
        vCard.anniversary shouldBe ann
    }


    @Test
    fun `birthday is written as BDAY`() {
        val bday = Birthday(LocalDate.of(121, 6, 30))
        val vCard = generate {
            birthDay = bday
        }
        vCard.birthday shouldBe bday
    }


    @Test
    fun `custom date is written as X-ABDATE`() {
        val date = XAbDate(LocalDate.of(121, 6, 30))
        val vCard = generate {
            customDates += LabeledProperty(date)
        }
        vCard.getProperty(XAbDate::class.java) shouldBe date
    }


    @Test
    fun `categories are written as CATEGORIES`() {
        val vCard = generate {
            categories += "cat1"
            categories += "cat2"
        }
        vCard.categories.values[0] shouldBe "cat1"
        vCard.categories.values[1] shouldBe "cat2"
    }

    @Test
    fun `no categories writes no CATEGORIES`() {
        val vCard = generate { }
        vCard.categories.shouldBeNull()
    }


    @Test
    fun `email is written as EMAIL`() {
        val vCard = generate {
            emails.add(LabeledProperty(Email("test@example.com")))
        }
        vCard.emails.first().value shouldBe "test@example.com"
    }


    @Test
    fun `vCard3 without FN uses organization as FN`() {
        val vCard = generate(version = VCardVersion.V3_0) {
            organization = Organization().apply {
                values.add("org")
                values.add("dept")
            }
            // other values should be ignored because organization is available
            nickName = LabeledProperty(Nickname().apply {
                values.add("nick1")
            })
        }
        vCard.formattedName.value shouldBe "org / dept"
    }

    @Test
    fun `vCard3 without FN uses nickname as FN`() {
        val vCard = generate(version = VCardVersion.V3_0) {
            nickName = LabeledProperty(Nickname().apply {
                values.add("nick1")
            })
            // other values should be ignored because nickname is available
            emails += LabeledProperty(Email("test@example.com"))
        }
        vCard.formattedName.value shouldBe "nick1"
    }

    @Test
    fun `vCard3 without FN uses email as FN`() {
        val vCard = generate(version = VCardVersion.V3_0) {
            emails += LabeledProperty(Email("test@example.com"))
            // other values should be ignored because email is available
            phoneNumbers += LabeledProperty(Telephone("+1 555 12345"))
        }
        vCard.formattedName.value shouldBe "test@example.com"
    }

    @Test
    fun `vCard3 without FN uses phone number as FN`() {
        val vCard = generate(version = VCardVersion.V3_0) {
            phoneNumbers += LabeledProperty(Telephone("+1 555 12345"))
            // other values should be ignored because phone is available
            uid = "uid"
        }
        vCard.formattedName.value shouldBe "+1 555 12345"
    }

    @Test
    fun `vCard3 without FN uses UID as FN`() {
        val vCard = generate(version = VCardVersion.V3_0) {
            uid = "uid"
        }
        vCard.formattedName.value shouldBe "uid"
    }

    @Test
    fun `vCard3 without FN and fallback values writes empty FN`() {
        val vCard = generate(version = VCardVersion.V3_0) { }
        vCard.formattedName.value shouldBe ""
    }

    @Test
    fun `vCard3 with display name writes FN`() {
        val vCard = generate(version = VCardVersion.V3_0) {
            displayName = "Display Name"
        }
        vCard.formattedName.value shouldBe "Display Name"
    }

    @Test
    fun `vCard4 without FN writes empty FN`() {
        val vCard = generate(version = VCardVersion.V4_0) { }
        vCard.formattedName.value shouldBe ""
    }

    @Test
    fun `vCard4 with display name writes FN`() {
        val vCard = generate(version = VCardVersion.V4_0) {
            displayName = "Display Name"
        }
        vCard.formattedName.value shouldBe "Display Name"
    }


    @Test
    fun `group in vCard3 is written with X-ADDRESSBOOKSERVER properties`() {
        val vCard = generate(VCardVersion.V3_0) {
            group = true
            members += "member1"
            displayName = "Sample vCard3 Group"
        }
        assertSoftly(vCard) {
            getProperty(XAddressBookServerKind::class.java).value shouldBe Kind.GROUP
            getProperty(XAddressBookServerMember::class.java).value shouldBe "urn:uuid:member1"
            formattedName.value shouldBe "Sample vCard3 Group"
            structuredName shouldBe StructuredName().apply {
                family = "Sample vCard3 Group"
            }
        }
    }

    @Test
    fun `group in vCard4 is written with KIND and MEMBER`() {
        val vCard = generate(VCardVersion.V4_0) {
            group = true
            members += "member1"
            displayName = "Sample vCard4 Group"
        }
        assertSoftly(vCard) {
            getProperty(Kind::class.java).value shouldBe Kind.GROUP
            members.first().value shouldBe "urn:uuid:member1"
            formattedName.value shouldBe "Sample vCard4 Group"
            structuredName.shouldBeNull()
        }
    }


    @Test
    fun `IMPP is written as IMPP`() {
        val vCard = generate {
            impps.add(LabeledProperty(Impp.xmpp("test@example.com")))
        }
        vCard.impps.first().uri shouldBe URI("xmpp:test@example.com")
    }


    @Test
    fun `vCard3 without name writes empty N`() {
        val vCard = generate(version = VCardVersion.V3_0) { }
        vCard.structuredName shouldBe StructuredName()
    }

    @Test
    fun `vCard4 without name writes no N`() {
        val vCard = generate(version = VCardVersion.V4_0) { }
        vCard.structuredName.shouldBeNull()
    }

    @Test
    fun `name parts are written as N`() {
        val vCard = generate(version = VCardVersion.V4_0) {
            prefix = "P1. P2."
            givenName = "Given"
            middleName = "Middle1 Middle2"
            familyName = "Family"
            suffix = "S1 S2"
        }
        vCard.structuredName shouldBe StructuredName().apply {
            prefixes += "P1."
            prefixes += "P2."
            given = "Given"
            additionalNames += "Middle1"
            additionalNames += "Middle2"
            family = "Family"
            suffixes += "S1"
            suffixes += "S2"
        }
    }


    @Test
    fun `note is written as NOTE`() {
        val vCard = generate { note = "Some Note" }
        vCard.notes.first().value shouldBe "Some Note"
    }


    @Test
    fun `organization, job title and description are written as ORG, TITLE and ROLE`() {
        val org = Organization().apply {
            values.add("Org")
            values.add("Dept")
        }
        val vCard = generate {
            organization = org
            jobTitle = "CEO"
            jobDescription = "Executive"
        }
        assertSoftly(vCard) {
            organization shouldBe org
            titles.first().value shouldBe "CEO"
            roles.first().value shouldBe "Executive"
        }
    }


    @Test
    fun `photo is written as PHOTO`() {
        val testPhoto = ByteArray(128)
        val vCard = generate { photo = testPhoto }
        vCard.photos.first() shouldBe Photo(testPhoto, ImageType.JPEG)
    }


    @Test
    fun `relation in vCard3 with ASSISTANT and CO_WORKER types is written as X-ABRELATEDNAMES`() {   // combination of custom type (assistant) and vCard4 standard type (co-worker)
        val vCard = generate(version = VCardVersion.V3_0) {
            relations += Related().apply {
                text = "My Assistant"
                types.add(CustomType.Related.ASSISTANT)
                types.add(RelatedType.CO_WORKER)
            }
        }
        assertSoftly(vCard.getProperty(XAbRelatedNames::class.java)) {
            value shouldBe "My Assistant"
            group shouldBe "item1"
        }
        assertSoftly(vCard.getProperty(XAbLabel::class.java)) {
            value shouldBe XAbRelatedNames.APPLE_ASSISTANT
            group shouldBe "item1"
        }
        vCard.relations.shouldBeEmpty()
    }

    @Test
    fun `relation in vCard3 with CHILD type is written as X-ABRELATEDNAMES`() {       // vCard4 standard type
        val vCard = generate(version = VCardVersion.V3_0) {
            relations += Related().apply {
                text = "My Child"
                types.add(RelatedType.CHILD)
            }
        }
        assertSoftly(vCard.getProperty(XAbRelatedNames::class.java)) {
            value shouldBe "My Child"
            group shouldBe "item1"
        }
        assertSoftly(vCard.getProperty(XAbLabel::class.java)) {
            value shouldBe XAbRelatedNames.APPLE_CHILD
            group shouldBe "item1"
        }
        vCard.relations.shouldBeEmpty()
    }

    @Test
    fun `relation in vCard3 with custom type is written as X-ABRELATEDNAMES with label`() {
        val vCard = generate(version = VCardVersion.V3_0) {
            relations += Related().apply {
                text = "Someone"
                types.add(RelatedType.get("Custom Relationship"))
            }
        }
        assertSoftly(vCard.getProperty(XAbRelatedNames::class.java)) {
            value shouldBe "Someone"
            group shouldBe "item1"
        }
        assertSoftly(vCard.getProperty(XAbLabel::class.java)) {
            value shouldBe "Custom Relationship"
            group shouldBe "item1"
        }
        vCard.relations.shouldBeEmpty()
    }

    @Test
    fun `relation in vCard3 without type is written as X-ABRELATEDNAMES with TYPE=other`() {
        val rel = Related.email("bigbrother@example.com")
        val vCard = generate(version = VCardVersion.V3_0) { relations += rel }
        assertSoftly(vCard.getProperty(XAbRelatedNames::class.java)) {
            value shouldBe "mailto:bigbrother@example.com"
            getParameter("TYPE") shouldBe "other"
            group.shouldBeNull()
        }
        vCard.relations.shouldBeEmpty()
    }

    @Test
    fun `relation in vCard3 with PARTNER type is written as X-ABRELATEDNAMES`() {       // custom type
        val vCard = generate(version = VCardVersion.V3_0) {
            relations += Related().apply {
                text = "My Partner"
                types.add(CustomType.Related.PARTNER)
            }
        }
        assertSoftly(vCard.getProperty(XAbRelatedNames::class.java)) {
            value shouldBe "My Partner"
            group shouldBe "item1"
        }
        assertSoftly(vCard.getProperty(XAbLabel::class.java)) {
            value shouldBe XAbRelatedNames.APPLE_PARTNER
            group shouldBe "item1"
        }
        vCard.relations.shouldBeEmpty()
    }

    @Test
    fun `relation in vCard4 is written as RELATED`() {
        val rel = Related.email("bigbrother@example.com")
        val vCard = generate(version = VCardVersion.V4_0) { relations += rel }
        vCard.relations.first() shouldBe rel
    }


    @Test
    fun `phone number is written as TEL`() {
        val vCard = generate {
            phoneNumbers.add(LabeledProperty(Telephone("+1 555 12345")))
        }
        vCard.telephoneNumbers.first().text shouldBe "+1 555 12345"
    }


    @Test
    fun `UID is written as UID`() {
        val vCard = generate { uid = "12345" }
        vCard.uid.value shouldBe "12345"
    }


    @Test
    fun `unknown properties are written`() {
        val vCard = generate {
            unknownProperties = "BEGIN:VCARD\r\n" +
                    "FUTURE-PROPERTY;X-TEST=test1;TYPE=uri:12345\r\n" +
                    "END:VCARD\r\n"
        }
        assertSoftly(vCard) {
            getExtendedProperty("FUTURE-PROPERTY").value shouldBe "12345"
            getExtendedProperty("FUTURE-PROPERTY").getParameter("X-TEST") shouldBe "test1"
        }
    }


    @Test
    fun `URL is written as URL`() {
        val vCard = generate { urls += LabeledProperty(Url("https://example.com")) }
        vCard.urls.first().value shouldBe "https://example.com"
    }


    @Test
    fun `phonetic names are written as X-PHONETIC properties`() {
        val vCard = generate {
            phoneticGivenName = "Given"
            phoneticMiddleName = "Middle"
            phoneticFamilyName = "Family"
        }
        assertSoftly(vCard) {
            getProperty(XPhoneticFirstName::class.java).value shouldBe "Given"
            getProperty(XPhoneticMiddleName::class.java).value shouldBe "Middle"
            getProperty(XPhoneticLastName::class.java).value shouldBe "Family"
        }
    }



    // test generator helpers

    @Test
    fun `addLabeledProperty() without label writes property without group`() {
        val vCard = generate {
            nickName = LabeledProperty(Nickname().apply {
                values.add("nick1")
            })
        }
        assertSoftly(vCard) {
            properties shouldHaveSize 4 /* PRODID + NICK + REV + FN */
            nickname.values.first() shouldBe "nick1"
        }

    }

    @Test
    fun `addLabeledProperty() with label writes property and X-ABLABEL in same group`() {
        val vCard = generate {
            nickName = LabeledProperty(Nickname().apply {
                values.add("nick1")
            }, "label1")
        }
        vCard.properties shouldHaveSize 5 /* PRODID + NICK + X-ABLABEL + FN + REV */
        assertSoftly(vCard.nickname) {
            values.first() shouldBe "nick1"
            group shouldBe "item1"
        }
        assertSoftly(vCard.getProperty(XAbLabel::class.java)) {
            value shouldBe "label1"
            group shouldBe "item1"
        }
    }

    @Test
    fun `addLabeledProperty() with label skips group used by unknown property`() {
        val vCard = generate {
            unknownProperties = "BEGIN:VCARD\n" +
                    "item1.X-TEST:This property is blocking the first item ID\n" +
                    "END:VCARD"
            nickName = LabeledProperty(Nickname().apply {
                values.add("nick1")
            }, "label1")
        }
        vCard.properties shouldHaveSize 6 /* PRODID + X-TEST + NICK + X-ABLABEL + FN + REV */
        assertSoftly(vCard.nickname) {
            values.first() shouldBe "nick1"
            group shouldBe "item2"
        }
        assertSoftly(vCard.getProperty(XAbLabel::class.java)) {
            value shouldBe "label1"
            group shouldBe "item2"
        }
    }


    @Test
    fun `rewritePartialDate() in vCard3 keeps date`() {
        val generator = ContactWriter(Contact(), VCardVersion.V3_0, testProductId)
        val date = Birthday(LocalDate.of(121, 6, 30))
        generator.rewritePartialDate(date)
        date.date shouldBe LocalDate.of(121, 6, 30)
        date.partialDate.shouldBeNull()
    }

    @Test
    fun `rewritePartialDate() in vCard4 keeps date`() {
        val generator = ContactWriter(Contact(), VCardVersion.V4_0, testProductId)
        val date = Birthday(LocalDate.of(121, 6, 30))
        generator.rewritePartialDate(date)
        date.date shouldBe LocalDate.of(121, 6, 30)
        date.partialDate.shouldBeNull()
        date.parameters.size() shouldBe 0
    }

    @Test
    fun `rewritePartialDate() in vCard3 converts partial date with year to date`() {
        val generator = ContactWriter(Contact(), VCardVersion.V3_0, testProductId)
        val date = Birthday(PartialDate.parse("20210730"))
        generator.rewritePartialDate(date)
        date.date shouldBe LocalDate.of(2021, 7, 30)
        date.partialDate.shouldBeNull()
        date.parameters.size() shouldBe 0
    }

    @Test
    fun `rewritePartialDate() in vCard4 keeps partial date with year`() {
        val generator = ContactWriter(Contact(), VCardVersion.V4_0, testProductId)
        val date = Birthday(PartialDate.parse("20210730"))
        generator.rewritePartialDate(date)
        date.date.shouldBeNull()
        date.partialDate shouldBe PartialDate.parse("20210730")
        date.parameters.size() shouldBe 0
    }

    @Test
    fun `rewritePartialDate() in vCard3 converts partial date without year to date with omit-year parameter`() {
        val generator = ContactWriter(Contact(), VCardVersion.V3_0, testProductId)
        val date = Birthday(PartialDate.parse("--0730"))
        generator.rewritePartialDate(date)
        date.date shouldBe LocalDate.of(1604, 7, 30)
        date.partialDate.shouldBeNull()
        date.parameters.size() shouldBe 1
        date.getParameter(Contact.DATE_PARAMETER_OMIT_YEAR) shouldBe "1604"
    }

    @Test
    fun `rewritePartialDate() in vCard4 keeps partial date without year`() {
        val generator = ContactWriter(Contact(), VCardVersion.V4_0, testProductId)
        val date = Birthday(PartialDate.parse("--0730"))
        generator.rewritePartialDate(date)
        date.date.shouldBeNull()
        date.partialDate shouldBe PartialDate.parse("--0730")
        date.parameters.size() shouldBe 0
    }


    // helpers

    private fun generate(version: VCardVersion = VCardVersion.V4_0, prepare: Contact.() -> Unit): VCard {
        val contact = Contact()
        contact.run(prepare)
        return ContactWriter(contact, version, testProductId).vCard
    }

}