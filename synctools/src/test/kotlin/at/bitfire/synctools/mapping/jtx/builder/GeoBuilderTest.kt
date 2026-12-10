/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.mapping.jtx.builder

import android.content.ContentValues
import android.content.Entity
import at.bitfire.synctools.icalendar.propertyListOf
import at.bitfire.synctools.mapping.jtx.JtxProperty
import at.techbee.jtx.JtxContract
import io.kotest.assertions.assertSoftly
import io.kotest.matchers.nulls.shouldBeNull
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

        assertSoftly(output.entityValues) {
            containsKey(JtxContract.JtxICalObject.GEO_LAT) shouldBe true
            get(JtxContract.JtxICalObject.GEO_LAT).shouldBeNull()
            containsKey(JtxContract.JtxICalObject.GEO_LONG) shouldBe true
            get(JtxContract.JtxICalObject.GEO_LONG).shouldBeNull()
        }
    }

    @Test
    fun `GEO stores latitude and longitude as Double`() {
        val task = VToDo(propertyListOf(Geo(48.2.toBigDecimal(), 16.3.toBigDecimal())))
        val main = VToDo()
        val output = Entity(ContentValues())

        builder.build(from = task, main = main, to = output)

        assertSoftly(output.entityValues) {
            getAsDouble(JtxContract.JtxICalObject.GEO_LAT) shouldBe 48.2
            getAsDouble(JtxContract.JtxICalObject.GEO_LONG) shouldBe 16.3
        }
    }

    @Test
    fun `No X-GEOFENCE-RADIUS`() {
        val task = VToDo()
        val output = Entity(ContentValues())

        builder.build(from = task, main = task, to = output)

        assertSoftly(output.entityValues) {
            containsKey(JtxContract.JtxICalObject.GEOFENCE_RADIUS) shouldBe true
            get(JtxContract.JtxICalObject.GEOFENCE_RADIUS).shouldBeNull()
        }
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

        assertSoftly(output.entityValues) {
            containsKey(JtxContract.JtxICalObject.GEOFENCE_RADIUS) shouldBe true
            get(JtxContract.JtxICalObject.GEOFENCE_RADIUS).shouldBeNull()
        }
    }
}
