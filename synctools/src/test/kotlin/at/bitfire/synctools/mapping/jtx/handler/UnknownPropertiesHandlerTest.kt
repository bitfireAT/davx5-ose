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
import net.fortuna.ical4j.model.Property
import net.fortuna.ical4j.model.component.VToDo
import net.fortuna.ical4j.model.parameter.XParameter
import net.fortuna.ical4j.model.property.Clazz
import net.fortuna.ical4j.model.property.XProperty
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.jvm.optionals.getOrNull

@RunWith(RobolectricTestRunner::class)
class UnknownPropertiesHandlerTest {

    private val handler = UnknownPropertiesHandler()

    @Test
    fun `No unknown sub-values`() {
        val input = Entity(ContentValues())
        val output = VToDo()

        handler.process(from = input, main = input, to = output)

        output.getProperty<XProperty>("X-UNKNOWN").getOrNull().shouldBeNull()
    }

    @Test
    fun `Sub-values with a different URI are ignored`() {
        val input = Entity(ContentValues())
        input.addSubValue(
            JtxContract.JtxCategory.CONTENT_URI,
            contentValuesOf(JtxContract.JtxUnknown.UNKNOWN_VALUE to """["X-UNKNOWN","ignored"]""")
        )
        val output = VToDo()

        handler.process(from = input, main = input, to = output)

        output.getProperty<XProperty>("X-UNKNOWN").getOrNull().shouldBeNull()
    }

    @Test
    fun `Single unknown property`() {
        val input = Entity(ContentValues())
        input.addSubValue(
            JtxContract.JtxUnknown.CONTENT_URI,
            contentValuesOf(JtxContract.JtxUnknown.UNKNOWN_VALUE to """["X-UNKNOWN","value"]""")
        )
        val output = VToDo()

        handler.process(from = input, main = input, to = output)

        val property = output.getProperty<XProperty>("X-UNKNOWN").getOrNull()
        property?.value shouldBe "value"
    }

    @Test
    fun `Multiple unknown properties`() {
        val input = Entity(ContentValues())
        input.addSubValue(
            JtxContract.JtxUnknown.CONTENT_URI,
            contentValuesOf(JtxContract.JtxUnknown.UNKNOWN_VALUE to """["X-UNKNOWN-1","one"]""")
        )
        input.addSubValue(
            JtxContract.JtxUnknown.CONTENT_URI,
            contentValuesOf(JtxContract.JtxUnknown.UNKNOWN_VALUE to """["X-UNKNOWN-2","two"]""")
        )
        val output = VToDo()

        handler.process(from = input, main = input, to = output)

        assertSoftly(output) {
            getProperty<XProperty>("X-UNKNOWN-1").getOrNull()?.value shouldBe "one"
            getProperty<XProperty>("X-UNKNOWN-2").getOrNull()?.value shouldBe "two"
        }
    }

    @Test
    fun `Unknown property with parameters`() {
        val input = Entity(ContentValues())
        input.addSubValue(
            JtxContract.JtxUnknown.CONTENT_URI,
            contentValuesOf(
                JtxContract.JtxUnknown.UNKNOWN_VALUE to """["X-UNKNOWN","value",{"X-CUSTOM":"custom-value"}]"""
            )
        )
        val output = VToDo()

        handler.process(from = input, main = input, to = output)

        assertSoftly(output.getProperty<XProperty>("X-UNKNOWN").getOrNull().shouldNotBeNull()) {
            value shouldBe "value"
            getParameter<XParameter>("X-CUSTOM")?.getOrNull()?.value shouldBe "custom-value"
        }
    }

    @Test
    fun `Known property stored as unknown property is restored`() {
        val input = Entity(ContentValues())
        input.addSubValue(
            JtxContract.JtxUnknown.CONTENT_URI,
            contentValuesOf(JtxContract.JtxUnknown.UNKNOWN_VALUE to """["CLASS","PRIVATE"]""")
        )
        val output = VToDo()

        handler.process(from = input, main = input, to = output)

        output.getProperty<Clazz>(Property.CLASS).getOrNull()?.value shouldBe "PRIVATE"
    }

    @Test
    fun `Unknown property with invalid JSON is ignored`() {
        val input = Entity(ContentValues())
        input.addSubValue(
            JtxContract.JtxUnknown.CONTENT_URI,
            contentValuesOf(JtxContract.JtxUnknown.UNKNOWN_VALUE to "not JSON")
        )
        input.addSubValue(
            JtxContract.JtxUnknown.CONTENT_URI,
            contentValuesOf(JtxContract.JtxUnknown.UNKNOWN_VALUE to """["X-UNKNOWN","value"]""")
        )
        val output = VToDo()

        handler.process(from = input, main = input, to = output)

        output.getProperty<XProperty>("X-UNKNOWN").getOrNull()?.value shouldBe "value"
    }
}
