/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.mapping.jtx.handler

import android.content.ContentValues
import android.content.Entity
import androidx.core.content.contentValuesOf
import at.bitfire.synctools.mapping.jtx.JtxProperty
import at.techbee.jtx.JtxContract
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import net.fortuna.ical4j.model.component.VToDo
import net.fortuna.ical4j.model.property.XProperty
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.jvm.optionals.getOrNull

@RunWith(RobolectricTestRunner::class)
class ExtendedStatusHandlerTest {

    private val handler = ExtendedStatusHandler()

    @Test
    fun `No EXTENDED_STATUS`() {
        val input = Entity(ContentValues())
        val output = VToDo()

        handler.process(from = input, main = input, to = output)

        output.getProperty<XProperty>(JtxProperty.X_XSTATUS).getOrNull().shouldBeNull()
    }

    @Test
    fun `EXTENDED_STATUS with value`() {
        val input = Entity(contentValuesOf(JtxContract.JtxICalObject.EXTENDED_STATUS to "IN-PROCESS"))
        val output = VToDo()

        handler.process(from = input, main = input, to = output)

        output.getProperty<XProperty>(JtxProperty.X_XSTATUS).getOrNull()?.value shouldBe "IN-PROCESS"
    }
}
