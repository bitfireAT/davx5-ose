/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.mapping.jtx.builder

import android.content.ContentValues
import android.content.Entity
import at.bitfire.synctools.icalendar.propertyListOf
import at.techbee.jtx.JtxContract
import io.kotest.assertions.assertSoftly
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import net.fortuna.ical4j.model.ParameterList
import net.fortuna.ical4j.model.component.VToDo
import net.fortuna.ical4j.model.parameter.AltRep
import net.fortuna.ical4j.model.property.Location
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.net.URI

@RunWith(RobolectricTestRunner::class)
class LocationBuilderTest {

    private val builder = LocationBuilder()

    @Test
    fun `No LOCATION`() {
        val task = VToDo()
        val output = Entity(ContentValues())

        builder.build(from = task, main = task, to = output)

        assertSoftly(output.entityValues) {
            containsKey(JtxContract.JtxICalObject.LOCATION) shouldBe true
            get(JtxContract.JtxICalObject.LOCATION).shouldBeNull()
            containsKey(JtxContract.JtxICalObject.LOCATION_ALTREP) shouldBe true
            get(JtxContract.JtxICalObject.LOCATION_ALTREP).shouldBeNull()
        }
    }

    @Test
    fun `LOCATION has value`() {
        val task = VToDo(propertyListOf(Location("Office")))
        val main = VToDo()
        val output = Entity(ContentValues())

        builder.build(from = task, main = main, to = output)

        assertSoftly(output.entityValues) {
            get(JtxContract.JtxICalObject.LOCATION) shouldBe "Office"
            containsKey(JtxContract.JtxICalObject.LOCATION_ALTREP) shouldBe true
            get(JtxContract.JtxICalObject.LOCATION_ALTREP).shouldBeNull()
        }
    }

    @Test
    fun `LOCATION with ALTREP`() {
        val task = VToDo(
            propertyListOf(
                Location(
                    ParameterList(listOf(AltRep(URI.create("https://example.com/location")))),
                    "Office"
                )
            )
        )
        val main = VToDo()
        val output = Entity(ContentValues())

        builder.build(from = task, main = main, to = output)

        assertSoftly(output.entityValues) {
            get(JtxContract.JtxICalObject.LOCATION) shouldBe "Office"
            get(JtxContract.JtxICalObject.LOCATION_ALTREP) shouldBe "https://example.com/location"
        }
    }
}
