/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.mapping.jtx.handler

import android.content.ContentValues
import android.content.Entity
import androidx.core.content.contentValuesOf
import at.techbee.jtx.JtxContract
import io.kotest.assertions.assertSoftly
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import net.fortuna.ical4j.model.Parameter
import net.fortuna.ical4j.model.component.VToDo
import net.fortuna.ical4j.model.parameter.AltRep
import net.fortuna.ical4j.model.property.Location
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.jvm.optionals.getOrNull

@RunWith(RobolectricTestRunner::class)
class LocationHandlerTest {

    private val handler = LocationHandler()

    @Test
    fun `No LOCATION`() {
        val input = Entity(ContentValues())
        val output = VToDo()

        handler.process(from = input, main = input, to = output)

        output.location.shouldBeNull()
    }

    @Test
    fun `LOCATION set`() {
        val input = Entity(contentValuesOf(JtxContract.JtxICalObject.LOCATION to "Vienna, Austria"))
        val output = VToDo()

        handler.process(from = input, main = input, to = output)

        output.location shouldBe Location("Vienna, Austria")
    }

    @Test
    fun `LOCATION with ALTREP`() {
        val input = Entity(
            contentValuesOf(
                JtxContract.JtxICalObject.LOCATION to "Office",
                JtxContract.JtxICalObject.LOCATION_ALTREP to "https://example.com/location"
            )
        )
        val output = VToDo()

        handler.process(from = input, main = input, to = output)

        assertSoftly(output.location.shouldNotBeNull()) {
            value shouldBe "Office"
            getParameter<AltRep>(Parameter.ALTREP)?.getOrNull()?.value shouldBe "https://example.com/location"
        }
    }

    @Test
    fun `ALTREP without LOCATION is ignored`() {
        val input = Entity(
            contentValuesOf(
                JtxContract.JtxICalObject.LOCATION_ALTREP to "https://example.com/location"
            )
        )
        val output = VToDo()

        handler.process(from = input, main = input, to = output)

        output.location.shouldBeNull()
    }
}
