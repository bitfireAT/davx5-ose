/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.storage

import android.content.ContentValues
import android.database.MatrixCursor
import androidx.core.content.contentValuesOf
import at.bitfire.synctools.test.shouldMatchIgnoringExtraFields
import io.kotest.assertions.assertSoftly
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ContentValuesHelpersTest {

    @Test
    fun `toContentValues() returns values of current cursor row`() {
        val columns = arrayOf("col1", "col2")
        val c = MatrixCursor(columns)
        c.addRow(arrayOf("row1_val1", "row1_val2"))
        c.moveToFirst()

        val values = c.toContentValues()

        values shouldMatchIgnoringExtraFields contentValuesOf(
            "col1" to "row1_val1",
            "col2" to "row1_val2"
        )
    }

    @Test
    fun `removeBlank() removes blank String values`() {
        val values = ContentValues()
        values.put("key1", "value")
        values.put("key2", 1L)
        values.put("key3", "")
        values.put("key4", "\n")
        values.put("key5", " \n ")
        values.put("key6", " ")

        values.removeBlank()

        assertSoftly(values) {
            getAsString("key1") shouldBe "value"
            getAsLong("key2") shouldBe 1L
            get("key3").shouldBeNull()
            get("key4").shouldBeNull()
            get("key5").shouldBeNull()
            get("key6").shouldBeNull()
        }
    }

}