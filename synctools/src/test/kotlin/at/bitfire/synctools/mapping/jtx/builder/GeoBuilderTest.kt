/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.mapping.jtx.builder

import android.content.ContentValues
import android.content.Entity
import androidx.core.content.contentValuesOf
import at.bitfire.synctools.icalendar.propertyListOf
import at.bitfire.synctools.mapping.jtx.JtxProperty
import at.bitfire.synctools.test.shouldMatchIgnoringExtraFields
import at.techbee.jtx.JtxContract
import io.kotest.matchers.shouldBe
import net.fortuna.ical4j.model.component.VToDo
import net.fortuna.ical4j.model.property.Geo
import net.fortuna.ical4j.model.property.XProperty
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class GeoBuilderTest {

    private val builder = GeoBuilder()

    @Test
    fun `No GEO`() {
        val task = VToDo()
        val output = Entity(ContentValues())

        builder.build(from = task, main = task, to = output)

        output.entityValues shouldMatchIgnoringExtraFields contentValuesOf(
            JtxContract.JtxICalObject.GEO_LAT to null,
            JtxContract.JtxICalObject.GEO_LONG to null
        )
    }

    @Test
    fun `GEO stores latitude and longitude as Double`() {
        val task = VToDo(propertyListOf(Geo(48.2.toBigDecimal(), 16.3.toBigDecimal())))
        val main = VToDo()
        val output = Entity(ContentValues())

        builder.build(from = task, main = main, to = output)

        output.entityValues shouldMatchIgnoringExtraFields contentValuesOf(
            JtxContract.JtxICalObject.GEO_LAT to 48.2,
            JtxContract.JtxICalObject.GEO_LONG to 16.3
        )
    }

    @Test
    fun `No X-GEOFENCE-RADIUS`() {
        val task = VToDo()
        val output = Entity(ContentValues())

        builder.build(from = task, main = task, to = output)

        output.entityValues shouldMatchIgnoringExtraFields contentValuesOf(
            JtxContract.JtxICalObject.GEOFENCE_RADIUS to null
        )
    }

    @Test
    fun `X-GEOFENCE-RADIUS valid value`() {
        val task = VToDo(propertyListOf(XProperty(JtxProperty.X_GEOFENCE_RADIUS, "500")))
        val main = VToDo()
        val output = Entity(ContentValues())

        builder.build(from = task, main = main, to = output)

        output.entityValues.getAsInteger(JtxContract.JtxICalObject.GEOFENCE_RADIUS) shouldBe 500
    }

    @Test
    fun `X-GEOFENCE-RADIUS invalid value`() {
        val task = VToDo(propertyListOf(XProperty(JtxProperty.X_GEOFENCE_RADIUS, "abc")))
        val main = VToDo()
        val output = Entity(ContentValues())

        builder.build(from = task, main = main, to = output)

        output.entityValues shouldMatchIgnoringExtraFields contentValuesOf(
            JtxContract.JtxICalObject.GEOFENCE_RADIUS to null
        )
    }
}
