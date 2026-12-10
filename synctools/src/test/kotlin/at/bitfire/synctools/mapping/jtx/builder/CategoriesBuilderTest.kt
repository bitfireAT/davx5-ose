/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.mapping.jtx.builder

import android.content.ContentValues
import android.content.Entity
import at.bitfire.synctools.icalendar.plusAssign
import at.techbee.jtx.JtxContract
import io.kotest.assertions.assertSoftly
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.shouldBe
import net.fortuna.ical4j.model.TextList
import net.fortuna.ical4j.model.component.VJournal
import net.fortuna.ical4j.model.property.Categories
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class CategoriesBuilderTest {

    private val builder = CategoriesBuilder()

    @Test
    fun `CATEGORIES with two values`() {
        val output = Entity(ContentValues())
        val journal = VJournal().apply {
            this += Categories(TextList("one", "two"))
        }
        val main = VJournal()

        builder.build(from = journal, main = main, output)

        output.subValues shouldHaveSize 2
        assertSoftly(output.subValues[0]) {
            uri shouldBe JtxContract.JtxCategory.CONTENT_URI
            values.getAsString(JtxContract.JtxCategory.TEXT) shouldBe "one"
        }
        assertSoftly(output.subValues[1]) {
            uri shouldBe JtxContract.JtxCategory.CONTENT_URI
            values.getAsString(JtxContract.JtxCategory.TEXT) shouldBe "two"
        }
    }
}
