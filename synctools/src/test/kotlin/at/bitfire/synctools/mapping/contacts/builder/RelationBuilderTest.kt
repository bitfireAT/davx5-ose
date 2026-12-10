/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.mapping.contacts.builder

import android.net.Uri
import android.provider.ContactsContract.CommonDataKinds.Relation
import at.bitfire.synctools.mapping.contacts.Contact
import at.bitfire.synctools.vcard.property.CustomType
import ezvcard.parameter.RelatedType
import ezvcard.property.Related
import io.kotest.assertions.assertSoftly
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class RelationBuilderTest {

    @Test
    fun `build() without relations returns no rows`() {
        RelationBuilder(Uri.EMPTY, null, Contact(), false).build().also { result ->
            result.shouldBeEmpty()
        }
    }


    @Test
    fun `build() sets MIMETYPE`() {
        val c = Contact().apply {
            relations += Related("somebody").apply {
                types += RelatedType.FRIEND
            }
        }
        RelationBuilder(Uri.EMPTY, null, c, false).build().also { result ->
            result[0].values[Relation.MIMETYPE] shouldBe Relation.CONTENT_ITEM_TYPE
        }
    }


    @Test
    fun `build() with text sets NAME`() {
        RelationBuilder(Uri.EMPTY, null, Contact().apply {
            relations += Related().apply {
                text = "Somebody"
                types += RelatedType.FRIEND
            }
        }, false).build().also { result ->
            result[0].values[Relation.NAME] shouldBe "Somebody"
        }
    }

    @Test
    fun `build() with text and URI sets NAME from text`() {
        RelationBuilder(Uri.EMPTY, null, Contact().apply {
            relations += Related("uri").apply {
                text = "Text"
                types += RelatedType.FRIEND
            }
        }, false).build().also { result ->
            result[0].values[Relation.NAME] shouldBe "Text"
        }
    }

    @Test
    fun `build() with URI sets NAME from URI`() {
        RelationBuilder(Uri.EMPTY, null, Contact().apply {
            relations += Related("somebody").apply {
                types += RelatedType.FRIEND
            }
        }, false).build().also { result ->
            result[0].values[Relation.NAME] shouldBe "somebody"
        }
    }


    @Test
    fun `build() with ASSISTANT type sets TYPE_ASSISTANT`() {
        RelationBuilder(Uri.EMPTY, null, Contact().apply {
            relations += Related("somebody").apply {
                types += CustomType.Related.ASSISTANT
            }
        }, false).build().also { result ->
            result[0].values[Relation.TYPE] shouldBe Relation.TYPE_ASSISTANT
        }
    }

    @Test
    fun `build() with BROTHER type sets TYPE_BROTHER`() {
        RelationBuilder(Uri.EMPTY, null, Contact().apply {
            relations += Related("somebody").apply {
                types += CustomType.Related.BROTHER
            }
        }, false).build().also { result ->
            result[0].values[Relation.TYPE] shouldBe Relation.TYPE_BROTHER
        }
    }

    @Test
    fun `build() with BROTHER and SIBLING types sets TYPE_BROTHER`() {
        RelationBuilder(Uri.EMPTY, null, Contact().apply {
            relations += Related("somebody").apply {
                types += RelatedType.SIBLING
                types += CustomType.Related.BROTHER
            }
        }, false).build().also { result ->
            result[0].values[Relation.TYPE] shouldBe Relation.TYPE_BROTHER
        }
    }

    @Test
    fun `build() with CHILD type sets TYPE_CHILD`() {
        RelationBuilder(Uri.EMPTY, null, Contact().apply {
            relations += Related("somebody").apply {
                types += RelatedType.CHILD
            }
        }, false).build().also { result ->
            result[0].values[Relation.TYPE] shouldBe Relation.TYPE_CHILD
        }
    }

    @Test
    fun `build() with DOMESTIC_PARTNER type sets TYPE_DOMESTIC_PARTNER`() {
        RelationBuilder(Uri.EMPTY, null, Contact().apply {
            relations += Related("somebody").apply {
                types += CustomType.Related.DOMESTIC_PARTNER
            }
        }, false).build().also { result ->
            result[0].values[Relation.TYPE] shouldBe Relation.TYPE_DOMESTIC_PARTNER
        }
    }

    @Test
    fun `build() with FATHER type sets TYPE_FATHER`() {
        RelationBuilder(Uri.EMPTY, null, Contact().apply {
            relations += Related("somebody").apply {
                types += CustomType.Related.FATHER
            }
        }, false).build().also { result ->
            result[0].values[Relation.TYPE] shouldBe Relation.TYPE_FATHER
        }
    }

    @Test
    fun `build() with FATHER and PARENT types sets TYPE_FATHER`() {
        RelationBuilder(Uri.EMPTY, null, Contact().apply {
            relations += Related("somebody").apply {
                types += RelatedType.PARENT
                types += CustomType.Related.FATHER
            }
        }, false).build().also { result ->
            result[0].values[Relation.TYPE] shouldBe Relation.TYPE_FATHER
        }
    }

    @Test
    fun `build() with FRIEND type sets TYPE_FRIEND`() {
        RelationBuilder(Uri.EMPTY, null, Contact().apply {
            relations += Related("somebody").apply {
                types += RelatedType.FRIEND
            }
        }, false).build().also { result ->
            result[0].values[Relation.TYPE] shouldBe Relation.TYPE_FRIEND
        }
    }

    @Test
    fun `build() with KIN type sets TYPE_RELATIVE`() {
        RelationBuilder(Uri.EMPTY, null, Contact().apply {
            relations += Related("somebody").apply {
                types += RelatedType.KIN
            }
        }, false).build().also { result ->
            result[0].values[Relation.TYPE] shouldBe Relation.TYPE_RELATIVE
        }
    }

    @Test
    fun `build() with MANAGER type sets TYPE_MANAGER`() {
        RelationBuilder(Uri.EMPTY, null, Contact().apply {
            relations += Related("somebody").apply {
                types += CustomType.Related.MANAGER
            }
        }, false).build().also { result ->
            result[0].values[Relation.TYPE] shouldBe Relation.TYPE_MANAGER
        }
    }

    @Test
    fun `build() with MOTHER type sets TYPE_MOTHER`() {
        RelationBuilder(Uri.EMPTY, null, Contact().apply {
            relations += Related("somebody").apply {
                types += CustomType.Related.MOTHER
            }
        }, false).build().also { result ->
            result[0].values[Relation.TYPE] shouldBe Relation.TYPE_MOTHER
        }
    }

    @Test
    fun `build() with MOTHER and PARENT types sets TYPE_MOTHER`() {
        RelationBuilder(Uri.EMPTY, null, Contact().apply {
            relations += Related("somebody").apply {
                types += RelatedType.PARENT
                types += CustomType.Related.MOTHER
            }
        }, false).build().also { result ->
            result[0].values[Relation.TYPE] shouldBe Relation.TYPE_MOTHER
        }
    }

    @Test
    fun `build() with type without Android mapping sets TYPE_CUSTOM and LABEL`() {
        // some value that has no Android mapping
        RelationBuilder(Uri.EMPTY, null, Contact().apply {
            relations += Related("somebody").apply {
                types += RelatedType.SWEETHEART
            }
        }, false).build().also { result ->
            assertSoftly(result[0].values) {
                get(Relation.TYPE) shouldBe Relation.TYPE_CUSTOM
                get(Relation.LABEL) shouldBe "Sweetheart"
            }
        }
    }

    @Test
    fun `build() with PARENT type sets TYPE_PARENT`() {
        RelationBuilder(Uri.EMPTY, null, Contact().apply {
            relations += Related("somebody").apply {
                types += RelatedType.PARENT
            }
        }, false).build().also { result ->
            result[0].values[Relation.TYPE] shouldBe Relation.TYPE_PARENT
        }
    }

    @Test
    fun `build() with PARTNER type sets TYPE_PARTNER`() {
        RelationBuilder(Uri.EMPTY, null, Contact().apply {
            relations += Related("somebody").apply {
                types += CustomType.Related.PARTNER
            }
        }, false).build().also { result ->
            result[0].values[Relation.TYPE] shouldBe Relation.TYPE_PARTNER
        }
    }

    @Test
    fun `build() with REFERRED_BY type sets TYPE_REFERRED_BY`() {
        RelationBuilder(Uri.EMPTY, null, Contact().apply {
            relations += Related("somebody").apply {
                types += CustomType.Related.REFERRED_BY
            }
        }, false).build().also { result ->
            result[0].values[Relation.TYPE] shouldBe Relation.TYPE_REFERRED_BY
        }
    }

    @Test
    fun `build() with SISTER type sets TYPE_SISTER`() {
        RelationBuilder(Uri.EMPTY, null, Contact().apply {
            relations += Related("somebody").apply {
                types += CustomType.Related.SISTER
            }
        }, false).build().also { result ->
            result[0].values[Relation.TYPE] shouldBe Relation.TYPE_SISTER
        }
    }

    @Test
    fun `build() with SISTER and SIBLING types sets TYPE_SISTER`() {
        RelationBuilder(Uri.EMPTY, null, Contact().apply {
            relations += Related("somebody").apply {
                types += RelatedType.SIBLING
                types += CustomType.Related.SISTER
            }
        }, false).build().also { result ->
            result[0].values[Relation.TYPE] shouldBe Relation.TYPE_SISTER
        }
    }

    @Test
    fun `build() with SPOUSE type sets TYPE_SPOUSE`() {
        RelationBuilder(Uri.EMPTY, null, Contact().apply {
            relations += Related("somebody").apply {
                types += RelatedType.SPOUSE
            }
        }, false).build().also { result ->
            result[0].values[Relation.TYPE] shouldBe Relation.TYPE_SPOUSE
        }
    }

}