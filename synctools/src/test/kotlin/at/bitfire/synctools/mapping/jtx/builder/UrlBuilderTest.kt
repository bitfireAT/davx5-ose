/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.mapping.jtx.builder

import android.content.ContentValues
import android.content.Entity
import androidx.core.content.contentValuesOf
import at.bitfire.synctools.icalendar.propertyListOf
import at.bitfire.synctools.test.shouldMatchIgnoringExtraFields
import at.techbee.jtx.JtxContract
import io.kotest.matchers.shouldBe
import net.fortuna.ical4j.model.component.VToDo
import net.fortuna.ical4j.model.property.Url
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.net.URI

@RunWith(RobolectricTestRunner::class)
class UrlBuilderTest {

    private val builder = UrlBuilder()

    @Test
    fun `No URL`() {
        val task = VToDo()
        val output = Entity(ContentValues())

        builder.build(from = task, main = task, to = output)

        output.entityValues shouldMatchIgnoringExtraFields contentValuesOf(JtxContract.JtxICalObject.URL to null)
    }

    @Test
    fun `URL has value`() {
        val task = VToDo(propertyListOf(Url(URI.create("https://example.com"))))
        val main = VToDo()
        val output = Entity(ContentValues())

        builder.build(from = task, main = main, to = output)

        output.entityValues.get(JtxContract.JtxICalObject.URL) shouldBe "https://example.com"
    }

    @Test
    fun `Invalid URL is handled`() {
        val task = VToDo(propertyListOf(Url(URI.create("invalid-url"))))
        val main = VToDo()
        val output = Entity(ContentValues())

        builder.build(from = task, main = main, to = output)

        output.entityValues.get(JtxContract.JtxICalObject.URL) shouldBe "invalid-url"
    }
}
