/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.mapping.contacts.builder

import android.net.Uri
import android.provider.ContactsContract.CommonDataKinds
import at.bitfire.synctools.mapping.contacts.Contact
import at.bitfire.synctools.mapping.contacts.LabeledProperty
import at.bitfire.synctools.vcard.property.CustomType
import ezvcard.parameter.TelephoneType
import ezvcard.property.Telephone
import ezvcard.util.TelUri
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldBeSingle
import io.kotest.matchers.shouldBe
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class PhoneBuilderTest {

    @Test
    fun `build() without phone numbers returns no rows`() {
        PhoneBuilder(Uri.EMPTY, null, Contact(), false).build().also { result ->
            result.shouldBeEmpty()
        }
    }


    @Test
    fun `build() with blank number returns no rows`() {
        PhoneBuilder(Uri.EMPTY, null, Contact().apply {
            phoneNumbers += LabeledProperty(Telephone(""))
        }, false).build().also { result ->
            result.shouldBeEmpty()
        }
    }

    @Test
    fun `build() with text number sets NUMBER`() {
        PhoneBuilder(Uri.EMPTY, null, Contact().apply {
            phoneNumbers += LabeledProperty(Telephone("+1 555 12345"))
        }, false).build().also { result ->
            result.shouldBeSingle().values[CommonDataKinds.Phone.NUMBER] shouldBe "+1 555 12345"
        }
    }

    @Test
    fun `build() with tel URI sets NUMBER`() {
        PhoneBuilder(Uri.EMPTY, null, Contact().apply {
            phoneNumbers += LabeledProperty(Telephone(TelUri.parse("tel:+1 555 12345")))
        }, false).build().also { result ->
            result.shouldBeSingle().values[CommonDataKinds.Phone.NUMBER] shouldBe "+1 555 12345"
        }
    }

    @Test
    fun `build() with tel URI with extension appends extension to NUMBER`() {
        PhoneBuilder(Uri.EMPTY, null, Contact().apply {
            phoneNumbers += LabeledProperty(Telephone(TelUri.Builder("+15551234567").extension("5555").build()))
        }, false).build().also { result ->
            result.shouldBeSingle().values[CommonDataKinds.Phone.NUMBER] shouldBe "+15551234567;5555"
        }
    }

    @Test
    fun `build() with tel URI without extension sets NUMBER`() {
        PhoneBuilder(Uri.EMPTY, null, Contact().apply {
            phoneNumbers += LabeledProperty(Telephone(TelUri.Builder("+15551234567").build()))
        }, false).build().also { result ->
            result.shouldBeSingle().values[CommonDataKinds.Phone.NUMBER] shouldBe "+15551234567"
        }
    }

    @Test
    fun `build() with tel URI already containing separator keeps NUMBER`() {
        PhoneBuilder(Uri.EMPTY, null, Contact().apply {
            phoneNumbers += LabeledProperty(Telephone(TelUri.parse("tel:+15551234567,5555;ext=5555")))
        }, false).build().also { result ->
            result.shouldBeSingle().values[CommonDataKinds.Phone.NUMBER] shouldBe "+15551234567,5555"
        }
    }


    @Test
    fun `build() with label sets LABEL`() {
        PhoneBuilder(Uri.EMPTY, null, Contact().apply {
            phoneNumbers += LabeledProperty(Telephone("+1 555 12345"), "Label")
        }, false).build().also { result ->
            result[0].values[CommonDataKinds.Phone.LABEL] shouldBe "Label"
        }
    }


    @Test
    fun `build() sets MIMETYPE`() {
        PhoneBuilder(Uri.EMPTY, null, Contact().apply {
            phoneNumbers += LabeledProperty(Telephone("+1 555 12345"))
        }, false).build().also { result ->
            result[0].values[CommonDataKinds.Phone.MIMETYPE] shouldBe CommonDataKinds.Phone.CONTENT_ITEM_TYPE
        }
    }


    @Test
    fun `build() without pref sets IS_PRIMARY=0`() {
        PhoneBuilder(Uri.EMPTY, null, Contact().apply {
            phoneNumbers += LabeledProperty(Telephone("+1 555 12345"))
        }, false).build().also { result ->
            result[0].values[CommonDataKinds.Phone.IS_PRIMARY] shouldBe 0
        }
    }

    @Test
    fun `build() with pref=1 sets IS_PRIMARY=1`() {
        PhoneBuilder(Uri.EMPTY, null, Contact().apply {
            phoneNumbers += LabeledProperty(Telephone("+1 555 12345").apply {
                pref = 1
            })
        }, false).build().also { result ->
            result[0].values[CommonDataKinds.Phone.IS_PRIMARY] shouldBe 1
        }
    }


    @Test
    fun `build() with ASSISTANT type sets TYPE_ASSISTANT`() {
        PhoneBuilder(Uri.EMPTY, null, Contact().apply {
            phoneNumbers += LabeledProperty(Telephone("+1 555 12345").apply {
                types.add(CustomType.Phone.ASSISTANT)
            })
        }, false).build().also { result ->
            result[0].values[CommonDataKinds.Phone.TYPE] shouldBe CommonDataKinds.Phone.TYPE_ASSISTANT
        }
    }

    @Test
    fun `build() with CALLBACK type sets TYPE_CALLBACK`() {
        PhoneBuilder(Uri.EMPTY, null, Contact().apply {
            phoneNumbers += LabeledProperty(Telephone("+1 555 12345").apply {
                types.add(CustomType.Phone.CALLBACK)
            })
        }, false).build().also { result ->
            result[0].values[CommonDataKinds.Phone.TYPE] shouldBe CommonDataKinds.Phone.TYPE_CALLBACK
        }
    }

    @Test
    fun `build() with CELL type sets TYPE_MOBILE`() {
        PhoneBuilder(Uri.EMPTY, null, Contact().apply {
            phoneNumbers += LabeledProperty(Telephone("+1 555 12345").apply {
                types.add(TelephoneType.CELL)
            })
        }, false).build().also { result ->
            result[0].values[CommonDataKinds.Phone.TYPE] shouldBe CommonDataKinds.Phone.TYPE_MOBILE
        }
    }

    @Test
    fun `build() with CELL and WORK types sets TYPE_WORK_MOBILE`() {
        PhoneBuilder(Uri.EMPTY, null, Contact().apply {
            phoneNumbers += LabeledProperty(Telephone("+1 555 12345").apply {
                types.add(TelephoneType.CELL)
                types.add(TelephoneType.WORK)
            })
        }, false).build().also { result ->
            result[0].values[CommonDataKinds.Phone.TYPE] shouldBe CommonDataKinds.Phone.TYPE_WORK_MOBILE
        }
    }

    @Test
    fun `build() with COMPANY_MAIN type sets TYPE_COMPANY_MAIN`() {
        PhoneBuilder(Uri.EMPTY, null, Contact().apply {
            phoneNumbers += LabeledProperty(Telephone("+1 555 12345").apply {
                types.add(CustomType.Phone.COMPANY_MAIN)
            })
        }, false).build().also { result ->
            result[0].values[CommonDataKinds.Phone.TYPE] shouldBe CommonDataKinds.Phone.TYPE_COMPANY_MAIN
        }
    }

    @Test
    fun `build() with FAX type sets TYPE_OTHER_FAX`() {
        PhoneBuilder(Uri.EMPTY, null, Contact().apply {
            phoneNumbers += LabeledProperty(Telephone("+1 555 12345").apply {
                types.add(TelephoneType.FAX)
            })
        }, false).build().also { result ->
            result[0].values[CommonDataKinds.Phone.TYPE] shouldBe CommonDataKinds.Phone.TYPE_OTHER_FAX
        }
    }

    @Test
    fun `build() with FAX and HOME types sets TYPE_FAX_HOME`() {
        PhoneBuilder(Uri.EMPTY, null, Contact().apply {
            phoneNumbers += LabeledProperty(Telephone("+1 555 12345").apply {
                types.add(TelephoneType.FAX)
                types.add(TelephoneType.HOME)
            })
        }, false).build().also { result ->
            result[0].values[CommonDataKinds.Phone.TYPE] shouldBe CommonDataKinds.Phone.TYPE_FAX_HOME
        }
    }

    @Test
    fun `build() with FAX and WORK types sets TYPE_FAX_WORK`() {
        PhoneBuilder(Uri.EMPTY, null, Contact().apply {
            phoneNumbers += LabeledProperty(Telephone("+1 555 12345").apply {
                types.add(TelephoneType.FAX)
                types.add(TelephoneType.WORK)
            })
        }, false).build().also { result ->
            result[0].values[CommonDataKinds.Phone.TYPE] shouldBe CommonDataKinds.Phone.TYPE_FAX_WORK
        }
    }

    @Test
    fun `build() with HOME type sets TYPE_HOME`() {
        PhoneBuilder(Uri.EMPTY, null, Contact().apply {
            phoneNumbers += LabeledProperty(Telephone("+1 555 12345").apply {
                types.add(TelephoneType.HOME)
            })
        }, false).build().also { result ->
            result[0].values[CommonDataKinds.Phone.TYPE] shouldBe CommonDataKinds.Phone.TYPE_HOME
        }
    }

    @Test
    fun `build() with ISDN type sets TYPE_ISDN`() {
        PhoneBuilder(Uri.EMPTY, null, Contact().apply {
            phoneNumbers += LabeledProperty(Telephone("+1 555 12345").apply {
                types.add(TelephoneType.ISDN)
            })
        }, false).build().also { result ->
            result[0].values[CommonDataKinds.Phone.TYPE] shouldBe CommonDataKinds.Phone.TYPE_ISDN
        }
    }

    @Test
    fun `build() with MMS type sets TYPE_MMS`() {
        PhoneBuilder(Uri.EMPTY, null, Contact().apply {
            phoneNumbers += LabeledProperty(Telephone("+1 555 12345").apply {
                types.add(CustomType.Phone.MMS)
            })
        }, false).build().also { result ->
            result[0].values[CommonDataKinds.Phone.TYPE] shouldBe CommonDataKinds.Phone.TYPE_MMS
        }
    }

    @Test
    fun `build() with type not in Android sets TYPE_OTHER`() {
        // some type which is not mapped in Android
        PhoneBuilder(Uri.EMPTY, null, Contact().apply {
            phoneNumbers += LabeledProperty(Telephone("+1 555 12345").apply {
                types.add(TelephoneType.VIDEO)
            })
        }, false).build().also { result ->
            result[0].values[CommonDataKinds.Phone.TYPE] shouldBe CommonDataKinds.Phone.TYPE_OTHER
        }
    }

    @Test
    fun `build() with PAGER type sets TYPE_PAGER`() {
        PhoneBuilder(Uri.EMPTY, null, Contact().apply {
            phoneNumbers += LabeledProperty(Telephone("+1 555 12345").apply {
                types.add(TelephoneType.PAGER)
            })
        }, false).build().also { result ->
            result[0].values[CommonDataKinds.Phone.TYPE] shouldBe CommonDataKinds.Phone.TYPE_PAGER
        }
    }

    @Test
    fun `build() with PAGER and WORK types sets TYPE_WORK_PAGER`() {
        PhoneBuilder(Uri.EMPTY, null, Contact().apply {
            phoneNumbers += LabeledProperty(Telephone("+1 555 12345").apply {
                types.add(TelephoneType.PAGER)
                types.add(TelephoneType.WORK)
            })
        }, false).build().also { result ->
            result[0].values[CommonDataKinds.Phone.TYPE] shouldBe CommonDataKinds.Phone.TYPE_WORK_PAGER
        }
    }

    @Test
    fun `build() with RADIO type sets TYPE_RADIO`() {
        PhoneBuilder(Uri.EMPTY, null, Contact().apply {
            phoneNumbers += LabeledProperty(Telephone("+1 555 12345").apply {
                types.add(CustomType.Phone.RADIO)
            })
        }, false).build().also { result ->
            result[0].values[CommonDataKinds.Phone.TYPE] shouldBe CommonDataKinds.Phone.TYPE_RADIO
        }
    }

    @Test
    fun `build() with WORK type sets TYPE_WORK`() {
        PhoneBuilder(Uri.EMPTY, null, Contact().apply {
            phoneNumbers += LabeledProperty(Telephone("+1 555 12345").apply {
                types.add(TelephoneType.WORK)
            })
        }, false).build().also { result ->
            result[0].values[CommonDataKinds.Phone.TYPE] shouldBe CommonDataKinds.Phone.TYPE_WORK
        }
    }

}
