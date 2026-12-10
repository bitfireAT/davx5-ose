/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.mapping.contacts.builder

import android.net.Uri
import at.bitfire.synctools.mapping.contacts.Contact
import at.bitfire.synctools.storage.BatchOperation
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.util.LinkedList

@RunWith(RobolectricTestRunner::class)
class DataRowBuilderTest {

    @Test
    fun `newDataRow() with readOnly sets is_read_only`() {
        val list = TestDataRowBuilder(Uri.EMPTY, 0, Contact(), true).build()
        list[0].values["is_read_only"] shouldBe 1
    }

    @Test
    fun `newDataRow() without readOnly doesn't set is_read_only`() {
        val list = TestDataRowBuilder(Uri.EMPTY, 0, Contact(), false).build()
        list[0].values["is_read_only"].shouldBeNull() // ensure value was not set
    }

    class TestDataRowBuilder(dataRowUri: Uri, rawContactId: Long?, contact: Contact, readOnly: Boolean)
        : DataRowBuilder("", dataRowUri, rawContactId, contact, readOnly) {
        override fun build(): List<BatchOperation.CpoBuilder> {
            return LinkedList<BatchOperation.CpoBuilder>().apply {
                add(newDataRow())
            }
        }
    }

}