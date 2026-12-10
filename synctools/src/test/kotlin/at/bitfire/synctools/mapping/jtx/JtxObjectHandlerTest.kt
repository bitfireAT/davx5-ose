/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.mapping.jtx

import android.content.Entity
import androidx.core.content.contentValuesOf
import at.bitfire.synctools.storage.TaskProvider
import at.bitfire.synctools.storage.jtx.JtxObjectAndExceptions
import at.techbee.jtx.JtxContract
import io.kotest.assertions.assertSoftly
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeTypeOf
import net.fortuna.ical4j.model.component.VJournal
import net.fortuna.ical4j.model.component.VToDo
import net.fortuna.ical4j.model.property.ProdId
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.jvm.optionals.getOrNull

@RunWith(RobolectricTestRunner::class)
class JtxObjectHandlerTest {

    private val handler = JtxObjectHandler(
        prodId = ProdId(javaClass.simpleName),
        attachmentFetcher = FakeAttachmentFetcher()
    )

    @Test
    fun `mapToCalendarComponents sets PRODID with jtx Board package name`() {
        val jtxObjectAndExceptions = JtxObjectAndExceptions(
            main = Entity(
                contentValuesOf(
                    JtxContract.JtxICalObject.COMPONENT to "VTODO",
                    JtxContract.JtxICalObject.UID to "uid"
                )
            ),
            exceptions = emptyList()
        )

        val result = handler.mapToCalendarComponents(jtxObjectAndExceptions)

        result.associatedComponents.prodId shouldBe ProdId("${javaClass.simpleName} (${TaskProvider.ProviderName.JtxBoard.packageName})")
    }

    @Test
    fun `mapToCalendarComponents maps VTODO component`() {
        val jtxObjectAndExceptions = JtxObjectAndExceptions(
            main = Entity(
                contentValuesOf(
                    JtxContract.JtxICalObject.COMPONENT to "VTODO",
                    JtxContract.JtxICalObject.UID to "uid"
                )
            ),
            exceptions = emptyList()
        )

        val result = handler.mapToCalendarComponents(jtxObjectAndExceptions)

        result.associatedComponents.main.shouldBeTypeOf<VToDo>()
    }

    @Test
    fun `mapToCalendarComponents maps VJOURNAL component`() {
        val jtxObjectAndExceptions = JtxObjectAndExceptions(
            main = Entity(
                contentValuesOf(
                    JtxContract.JtxICalObject.COMPONENT to "VJOURNAL",
                    JtxContract.JtxICalObject.UID to "uid"
                )
            ),
            exceptions = emptyList()
        )

        val result = handler.mapToCalendarComponents(jtxObjectAndExceptions)

        result.associatedComponents.main.shouldBeTypeOf<VJournal>()
    }

    @Test
    fun `mapToCalendarComponents returns UID`() {
        val jtxObjectAndExceptions = JtxObjectAndExceptions(
            main = Entity(
                contentValuesOf(
                    JtxContract.JtxICalObject.COMPONENT to "VTODO",
                    JtxContract.JtxICalObject.UID to "uid"
                )
            ),
            exceptions = emptyList()
        )

        val result = handler.mapToCalendarComponents(jtxObjectAndExceptions)

        assertSoftly(result) {
            generatedUid shouldBe false
            uid shouldBe "uid"
        }
    }

    @Test
    fun `mapToCalendarComponents creates UID`() {
        val jtxObjectAndExceptions = JtxObjectAndExceptions(
            main = Entity(
                contentValuesOf(
                    JtxContract.JtxICalObject.COMPONENT to "VTODO",
                    JtxContract.JtxICalObject.RRULE to "FREQ=DAILY"
                    // No UID
                )
            ),
            exceptions = listOf(
                Entity(
                    contentValuesOf(
                        JtxContract.JtxICalObject.COMPONENT to "VTODO",
                        JtxContract.JtxICalObject.RECURID to "20260619",
                        // No UID
                    )
                )
            ),
        )

        val result = handler.mapToCalendarComponents(jtxObjectAndExceptions)

        assertSoftly(result) {
            generatedUid shouldBe true
            uid.shouldNotBeNull()
            associatedComponents.main?.uid?.getOrNull()?.value shouldBe result.uid
            associatedComponents.exceptions.first().uid?.getOrNull()?.value shouldBe result.uid
        }
    }
}
