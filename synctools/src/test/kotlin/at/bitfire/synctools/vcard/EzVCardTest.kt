/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.vcard

import ezvcard.Ezvcard
import ezvcard.VCard
import ezvcard.VCardVersion
import ezvcard.property.Address
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import org.junit.Test

class EzVCardTest {

    // https://github.com/mangstadt/ez-vcard/issues/140
    @Test()
    fun `Parse KIND GROUP in uppercase`() {
        val vCard = Ezvcard.parse("BEGIN:VCARD\r\n" +
                "VERSION:4.0\r\n" +
                "KIND:GROUP\r\n" +
                "END:VCARD").first()
        vCard.kind.isGroup shouldBe true
    }

    @Test
    fun `Parse PHOTO binary encoding (vCard3)`() {
        val vCard = Ezvcard.parse("BEGIN:VCARD\r\n" +
                "VERSION:3.0\r\n" +
                "PHOTO;ENCODING=b;TYPE=JPEG:dGVzdA==\r\n" +
                "END:VCARD").first()
        // decodes binary data
        vCard.photos.first().data shouldBe "test".toByteArray()
    }

    @Test
    fun `Parse PHOTO data URI (vCard3)`() {
        val vCard = Ezvcard.parse("BEGIN:VCARD\r\n" +
                "VERSION:3.0\r\n" +
                "PHOTO;VALUE=uri:data:image/png;base64,dGVzdA==\r\n" +
                "END:VCARD").first()
        val photo = vCard.photos.first()
        // decodes binary data
        photo.data shouldBe "test".toByteArray()
    }

    @Test
    fun `Parse PHOTO data URI (vCard4)`() {
        val vCard = Ezvcard.parse("BEGIN:VCARD\r\n" +
                "VERSION:4.0\r\n" +
                "PHOTO:data:image/png;base64,dGVzdA==\r\n" +
                "END:VCARD").first()
        // decodes data URI
        vCard.photos.first().data shouldBe "test".toByteArray()
    }

    @Test
    fun `Parse REV in UTC`() {
        val vCard = Ezvcard.parse("BEGIN:VCARD\r\n" +
                "VERSION:4.0\r\n" +
                "REV:20161218T201900Z\r\n" +
                "END:VCARD").first()
        vCard.revision.shouldNotBeNull()
    }

    @Test
    fun `Parse REV in UTC with milliseconds`() {
        val vCard = Ezvcard.parse("BEGIN:VCARD\r\n" +
                "VERSION:4.0\r\n" +
                "REV:2016-11-27T15:49:53.762Z\r\n" +
                "END:VCARD").first()
        vCard.revision.shouldNotBeNull()
    }

    @Test
    fun `Parse REV without time zone`() {
        val vCard = Ezvcard.parse("BEGIN:VCARD\r\n" +
                "VERSION:4.0\r\n" +
                "REV:20161218T201900\r\n" +
                "END:VCARD").first()
        vCard.revision.shouldNotBeNull()
    }

    @Test
    fun `Parse REV with hour offset`() {
        val vCard = Ezvcard.parse("BEGIN:VCARD\r\n" +
                "VERSION:4.0\r\n" +
                "REV:20161218T201900-05\r\n" +
                "END:VCARD").first()
        vCard.revision.shouldNotBeNull()
    }

    @Test
    fun `Parse REV with hour and minute offset`() {
        val vCard = Ezvcard.parse("BEGIN:VCARD\r\n" +
                "VERSION:4.0\r\n" +
                "REV:20161218T201900-0530\r\n" +
                "END:VCARD").first()
        vCard.revision.shouldNotBeNull()
    }

    @Test
    fun `Generate caret-encoded LABEL with newline`() {
        val vCard = VCard()
        vCard.addAddress(Address().apply {
            label = "Li^ne 1,1\n- \" -"
            streetAddress = "Line 1"
            country = "Line 2"
        })
        val str = Ezvcard.write(vCard)
                .version(VCardVersion.V4_0)
                .caretEncoding(true)
                .go().lines().filter { it.startsWith("ADR") }.first()
        // Note: newline is intentionally encoded to \n, not ^n – see https://github.com/mangstadt/ez-vcard/issues/115
        str shouldBe "ADR;LABEL=\"Li^^ne 1,1\\n- ^' -\":;;Line 1;;;;Line 2"
    }

}