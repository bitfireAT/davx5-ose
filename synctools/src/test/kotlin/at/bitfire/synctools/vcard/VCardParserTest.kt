/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.vcard

import at.bitfire.synctools.vcard.property.XAbDate
import ezvcard.VCardVersion
import io.kotest.assertions.assertSoftly
import io.kotest.assertions.withClue
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import org.junit.Test
import java.io.StringReader

class VCardParserTest {

    @Test
    fun `parse() with vCard 3`() {
        val vCardString = """BEGIN:VCARD
VERSION:3.0
UID:test-uid
FN:Test Contact
N:Lastname;Firstname;;;
END:VCARD"""

        val parser = VCardParser()
        val vCard = parser.parse(StringReader(vCardString))

        assertSoftly(vCard.shouldNotBeNull()) {
            version shouldBe VCardVersion.V3_0
            uid.value shouldBe "test-uid"
            formattedName.value shouldBe "Test Contact"
            structuredName.given shouldBe "Firstname"
            structuredName.family shouldBe "Lastname"
        }
    }

    @Test
    fun `parse() with vCard 4`() {
        val vCardString = """BEGIN:VCARD
VERSION:4.0
UID:test-uid-4
FN:Test Contact 4
N:Lastname;Firstname;;;
END:VCARD"""

        val parser = VCardParser()
        val vCard = parser.parse(StringReader(vCardString))

        assertSoftly(vCard.shouldNotBeNull()) {
            version shouldBe VCardVersion.V4_0
            uid.value shouldBe "test-uid-4"
            formattedName.value shouldBe "Test Contact 4"
            structuredName.given shouldBe "Firstname"
            structuredName.family shouldBe "Lastname"
        }
    }

    @Test
    fun `parse() with multiple vCards returns only first one`() {
        val vCardString = """BEGIN:VCARD
VERSION:3.0
UID:uid1
FN:Contact 1
END:VCARD
BEGIN:VCARD
VERSION:4.0
UID:uid2
FN:Contact 2
END:VCARD"""

        val parser = VCardParser()
        val vCard = parser.parse(StringReader(vCardString))

        assertSoftly(vCard.shouldNotBeNull()) {
            uid.value shouldBe "uid1"
            formattedName.value shouldBe "Contact 1"
        }
    }

    @Test
    fun `parse() with custom property returns typed property`() {
        val vCardString = """BEGIN:VCARD
VERSION:3.0
UID:test-uid
FN:Test Contact
X-ABDATE:20210729
END:VCARD"""

        val parser = VCardParser()
        val vCard = parser.parse(StringReader(vCardString))

        vCard.shouldNotBeNull()
        // X-ABDATE is a custom property that should be parsed as XAbDate
        val xAbDate = vCard.getProperty(XAbDate::class.java)
        withClue("X-ABDATE should be parsed as XAbDate") { xAbDate.shouldNotBeNull() }
    }

    @Test
    fun `parse() with empty input returns null`() {
        val parser = VCardParser()
        val vCard = parser.parse(StringReader(""))
        vCard.shouldBeNull()
    }

    @Test
    fun `parse() with non-vCard text returns null`() {
        // no BEGIN:VCARD/END:VCARD at all, so there's nothing to return - but it doesn't throw either
        val parser = VCardParser()
        val vCard = parser.parse(StringReader("this is not a vCard\njust some random text\n"))
        vCard.shouldBeNull()
    }

    @Test
    fun `parse() skips malformed line`() {
        // a line without a colon is malformed and gets skipped, rest of the vCard still parses
        val vCardString = """BEGIN:VCARD
VERSION:3.0
UID:test-uid
this line has no colon and is malformed
FN:Test Contact
END:VCARD"""

        val parser = VCardParser()
        val vCard = parser.parse(StringReader(vCardString))

        assertSoftly(vCard.shouldNotBeNull()) {
            uid.value shouldBe "test-uid"
            formattedName.value shouldBe "Test Contact"
        }
    }

    @Test
    fun `parse() with unparsable value does not throw`() {
        // REV expects a timestamp; a garbage value doesn't cause an exception
        val vCardString = """BEGIN:VCARD
VERSION:3.0
UID:test-uid
FN:Test Contact
REV:not-a-valid-timestamp
END:VCARD"""

        val parser = VCardParser()
        val vCard = parser.parse(StringReader(vCardString))

        vCard.shouldNotBeNull().uid.value shouldBe "test-uid"
    }

}
