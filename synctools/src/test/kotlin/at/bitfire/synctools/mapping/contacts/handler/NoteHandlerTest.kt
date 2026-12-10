/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.mapping.contacts.handler

import android.content.ContentValues
import android.provider.ContactsContract.CommonDataKinds.Note
import at.bitfire.synctools.mapping.contacts.Contact
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class NoteHandlerTest {

    @Test
    fun `handle() with empty NOTE sets no note`() {
        val contact = Contact()
        NoteHandler.handle(ContentValues().apply {
            putNull(Note.NOTE)
        }, contact)
        contact.note.shouldBeNull()
    }

    @Test
    fun `handle() with NOTE sets note`() {
        val contact = Contact()
        NoteHandler.handle(ContentValues().apply {
            put(Note.NOTE, "Some Note")
        }, contact)
        contact.note shouldBe "Some Note"
    }

}