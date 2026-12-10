/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.mapping.contacts.builder

import android.net.Uri
import android.provider.ContactsContract.CommonDataKinds
import at.bitfire.synctools.mapping.contacts.Contact
import io.kotest.assertions.assertSoftly
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldBeSingle
import io.kotest.matchers.shouldBe
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class NoteBuilderTest {

    @Test
    fun `build() without note returns no rows`() {
        NoteBuilder(Uri.EMPTY, null, Contact(), false).build().also { result ->
            result.shouldBeEmpty()
        }
    }

    @Test
    fun `build() with blank note returns no rows`() {
        NoteBuilder(Uri.EMPTY, null, Contact().apply {
            note = ""
        }, false).build().also { result ->
            result.shouldBeEmpty()
        }
    }

    @Test
    fun `build() with note sets NOTE`() {
        NoteBuilder(Uri.EMPTY, null, Contact().apply {
            note = "Some Note"
        }, false).build().also { result ->
            assertSoftly(result.shouldBeSingle().values) {
                get(CommonDataKinds.Note.MIMETYPE) shouldBe CommonDataKinds.Note.CONTENT_ITEM_TYPE
                get(CommonDataKinds.Note.NOTE) shouldBe "Some Note"
            }
        }
    }

}