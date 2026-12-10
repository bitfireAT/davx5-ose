/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.mapping.jtx.builder

import android.content.ContentValues
import android.content.Entity
import androidx.core.content.contentValuesOf
import at.bitfire.synctools.icalendar.plusAssign
import at.bitfire.synctools.test.shouldMatch
import at.techbee.jtx.JtxContract
import io.kotest.assertions.assertSoftly
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldBeSingle
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.shouldBe
import net.fortuna.ical4j.model.component.VJournal
import net.fortuna.ical4j.model.component.VToDo
import net.fortuna.ical4j.model.property.Resources
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ResourcesBuilderTest {

    private val builder = ResourcesBuilder()

    @Test
    fun `VTODO without resources`() {
        val output = Entity(ContentValues())
        val task = VToDo()

        builder.build(from = task, main = task, output)

        output.subValues.shouldBeEmpty()
    }

    @Test
    fun `VTODO with single resource`() {
        val output = Entity(ContentValues())
        val task = VToDo().apply {
            this += Resources("resource")
        }
        val main = VToDo()

        builder.build(from = task, main = main, output)

        assertSoftly(output.subValues.shouldBeSingle()) {
            uri shouldBe JtxContract.JtxResource.CONTENT_URI
            values shouldMatch contentValuesOf(
                JtxContract.JtxResource.TEXT to "resource",
                JtxContract.JtxResource.ID to 0L,
                JtxContract.JtxResource.LANGUAGE to null,
                JtxContract.JtxResource.OTHER to null
            )
        }
    }

    @Test
    fun `VTODO with multiple resources`() {
        val output = Entity(ContentValues())
        val task = VToDo().apply {
            this += Resources(listOf("one", "two"))
            this += Resources("three")
        }

        builder.build(from = task, main = task, output)

        output.subValues shouldHaveSize 3
        assertSoftly(output.subValues[0]) {
            uri shouldBe JtxContract.JtxResource.CONTENT_URI
            values.getAsString(JtxContract.JtxResource.TEXT) shouldBe "one"
        }
        assertSoftly(output.subValues[1]) {
            uri shouldBe JtxContract.JtxResource.CONTENT_URI
            values.getAsString(JtxContract.JtxResource.TEXT) shouldBe "two"
        }
        assertSoftly(output.subValues[2]) {
            uri shouldBe JtxContract.JtxResource.CONTENT_URI
            values.getAsString(JtxContract.JtxResource.TEXT) shouldBe "three"
        }
    }

    @Test
    fun `VJOURNAL should ignore RESOURCES properties`() {
        val output = Entity(ContentValues())
        val journal = VJournal().apply {
            this += Resources(listOf("one", "two"))
        }

        builder.build(from = journal, main = journal, output)

        output.subValues.shouldBeEmpty()
    }
}
