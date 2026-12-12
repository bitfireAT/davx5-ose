/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.mapping.calendar

import android.content.ContentValues
import android.provider.CalendarContract.Attendees
import androidx.core.content.contentValuesOf
import at.bitfire.synctools.test.containColumnsOf
import io.kotest.assertions.assertSoftly
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.should
import io.kotest.matchers.shouldBe
import net.fortuna.ical4j.model.Parameter
import net.fortuna.ical4j.model.parameter.CuType
import net.fortuna.ical4j.model.parameter.Role
import net.fortuna.ical4j.model.property.Attendee
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.jvm.optionals.getOrNull

@RunWith(RobolectricTestRunner::class)
class AttendeeMappingsTest {

    companion object {
        const val DEFAULT_ORGANIZER = "organizer@example.com"

        val CuTypeFancy = CuType("X-FANCY")
        val RoleFancy = Role("X-FANCY")
    }

    @Test
    fun `androidToICalendar() with TYPE_REQUIRED and RELATIONSHIP_ATTENDEE`() {
        val result = androidToICalendar(contentValuesOf(
            Attendees.ATTENDEE_TYPE to Attendees.TYPE_REQUIRED,
            Attendees.ATTENDEE_RELATIONSHIP to Attendees.RELATIONSHIP_ATTENDEE
        ))

        assertSoftly(result) {
            cuType.shouldBeNull()
            role.shouldBeNull()
        }
    }

    @Test
    fun `androidToICalendar() with TYPE_REQUIRED and RELATIONSHIP_ORGANIZER`() {
        val result = androidToICalendar(contentValuesOf(
            Attendees.ATTENDEE_TYPE to Attendees.TYPE_REQUIRED,
            Attendees.ATTENDEE_RELATIONSHIP to Attendees.RELATIONSHIP_ORGANIZER
        ))

        assertSoftly(result) {
            cuType.shouldBeNull()
            role.shouldBeNull()
        }
    }

    @Test
    fun `androidToICalendar() with TYPE_REQUIRED and RELATIONSHIP_PERFORMER`() {
        val result = androidToICalendar(contentValuesOf(
            Attendees.ATTENDEE_TYPE to Attendees.TYPE_REQUIRED,
            Attendees.ATTENDEE_RELATIONSHIP to Attendees.RELATIONSHIP_PERFORMER
        ))

        assertSoftly(result) {
            cuType shouldBe CuType.GROUP
            role.shouldBeNull()
        }
    }

    @Test
    fun `androidToICalendar() with TYPE_REQUIRED and RELATIONSHIP_SPEAKER`() {
        val result = androidToICalendar(contentValuesOf(
            Attendees.ATTENDEE_TYPE to Attendees.TYPE_REQUIRED,
            Attendees.ATTENDEE_RELATIONSHIP to Attendees.RELATIONSHIP_SPEAKER
        ))

        assertSoftly(result) {
            cuType.shouldBeNull()
            role shouldBe Role.CHAIR
        }
    }

    @Test
    fun `androidToICalendar() with TYPE_REQUIRED and RELATIONSHIP_NONE`() {
        val result = androidToICalendar(contentValuesOf(
            Attendees.ATTENDEE_TYPE to Attendees.TYPE_REQUIRED,
            Attendees.ATTENDEE_RELATIONSHIP to Attendees.RELATIONSHIP_NONE
        ))

        assertSoftly(result) {
            cuType shouldBe CuType.UNKNOWN
            role.shouldBeNull()
        }
    }


    @Test
    fun `androidToICalendar() with TYPE_OPTIONAL and RELATIONSHIP_ATTENDEE`() {
        val result = androidToICalendar(contentValuesOf(
            Attendees.ATTENDEE_TYPE to Attendees.TYPE_OPTIONAL,
            Attendees.ATTENDEE_RELATIONSHIP to Attendees.RELATIONSHIP_ATTENDEE
        ))

        assertSoftly(result) {
            cuType.shouldBeNull()
            role shouldBe Role.OPT_PARTICIPANT
        }
    }

    @Test
    fun `androidToICalendar() with TYPE_OPTIONAL and RELATIONSHIP_ORGANIZER`() {
        val result = androidToICalendar(contentValuesOf(
            Attendees.ATTENDEE_TYPE to Attendees.TYPE_OPTIONAL,
            Attendees.ATTENDEE_RELATIONSHIP to Attendees.RELATIONSHIP_ORGANIZER
        ))

        assertSoftly(result) {
            cuType.shouldBeNull()
            role shouldBe Role.OPT_PARTICIPANT
        }
    }

    @Test
    fun `androidToICalendar() with TYPE_OPTIONAL and RELATIONSHIP_PERFORMER`() {
        val result = androidToICalendar(contentValuesOf(
            Attendees.ATTENDEE_TYPE to Attendees.TYPE_OPTIONAL,
            Attendees.ATTENDEE_RELATIONSHIP to Attendees.RELATIONSHIP_PERFORMER
        ))

        assertSoftly(result) {
            cuType shouldBe CuType.GROUP
            role shouldBe Role.OPT_PARTICIPANT
        }
    }

    @Test
    fun `androidToICalendar() with TYPE_OPTIONAL and RELATIONSHIP_SPEAKER`() {
        val result = androidToICalendar(contentValuesOf(
            Attendees.ATTENDEE_TYPE to Attendees.TYPE_OPTIONAL,
            Attendees.ATTENDEE_RELATIONSHIP to Attendees.RELATIONSHIP_SPEAKER
        ))

        assertSoftly(result) {
            cuType.shouldBeNull()
            role shouldBe Role.CHAIR
        }
    }

    @Test
    fun `androidToICalendar() with TYPE_OPTIONAL and RELATIONSHIP_NONE`() {
        val result = androidToICalendar(contentValuesOf(
            Attendees.ATTENDEE_TYPE to Attendees.TYPE_OPTIONAL,
            Attendees.ATTENDEE_RELATIONSHIP to Attendees.RELATIONSHIP_NONE
        ))

        assertSoftly(result) {
            cuType shouldBe CuType.UNKNOWN
            role shouldBe Role.OPT_PARTICIPANT
        }
    }


    @Test
    fun `androidToICalendar() with TYPE_NONE and RELATIONSHIP_ATTENDEE`() {
        val result = androidToICalendar(contentValuesOf(
            Attendees.ATTENDEE_TYPE to Attendees.TYPE_NONE,
            Attendees.ATTENDEE_RELATIONSHIP to Attendees.RELATIONSHIP_ATTENDEE
        ))

        assertSoftly(result) {
            cuType.shouldBeNull()
            role.shouldBeNull()
        }
    }

    @Test
    fun `androidToICalendar() with TYPE_NONE and RELATIONSHIP_ORGANIZER`() {
        val result = androidToICalendar(contentValuesOf(
            Attendees.ATTENDEE_TYPE to Attendees.TYPE_NONE,
            Attendees.ATTENDEE_RELATIONSHIP to Attendees.RELATIONSHIP_ORGANIZER
        ))

        assertSoftly(result) {
            cuType.shouldBeNull()
            role.shouldBeNull()
        }
    }

    @Test
    fun `androidToICalendar() with TYPE_NONE and RELATIONSHIP_PERFORMER`() {
        val result = androidToICalendar(contentValuesOf(
            Attendees.ATTENDEE_TYPE to Attendees.TYPE_NONE,
            Attendees.ATTENDEE_RELATIONSHIP to Attendees.RELATIONSHIP_PERFORMER
        ))

        assertSoftly(result) {
            cuType shouldBe CuType.GROUP
            role.shouldBeNull()
        }
    }

    @Test
    fun `androidToICalendar() with TYPE_NONE and RELATIONSHIP_SPEAKER`() {
        val result = androidToICalendar(contentValuesOf(
            Attendees.ATTENDEE_TYPE to Attendees.TYPE_NONE,
            Attendees.ATTENDEE_RELATIONSHIP to Attendees.RELATIONSHIP_SPEAKER
        ))

        assertSoftly(result) {
            cuType.shouldBeNull()
            role shouldBe Role.CHAIR
        }
    }

    @Test
    fun `androidToICalendar() with TYPE_NONE and RELATIONSHIP_NONE`() {
        val result = androidToICalendar(contentValuesOf(
            Attendees.ATTENDEE_TYPE to Attendees.TYPE_NONE,
            Attendees.ATTENDEE_RELATIONSHIP to Attendees.RELATIONSHIP_NONE
        ))

        assertSoftly(result) {
            cuType shouldBe CuType.UNKNOWN
            role.shouldBeNull()
        }
    }


    @Test
    fun `androidToICalendar() with TYPE_RESOURCE and RELATIONSHIP_ATTENDEE`() {
        val result = androidToICalendar(contentValuesOf(
            Attendees.ATTENDEE_TYPE to Attendees.TYPE_RESOURCE,
            Attendees.ATTENDEE_RELATIONSHIP to Attendees.RELATIONSHIP_ATTENDEE
        ))

        assertSoftly(result) {
            cuType shouldBe CuType.RESOURCE
            role.shouldBeNull()
        }
    }

    @Test
    fun `androidToICalendar() with TYPE_RESOURCE and RELATIONSHIP_ORGANIZER`() {
        val result = androidToICalendar(contentValuesOf(
            Attendees.ATTENDEE_TYPE to Attendees.TYPE_RESOURCE,
            Attendees.ATTENDEE_RELATIONSHIP to Attendees.RELATIONSHIP_ORGANIZER
        ))

        assertSoftly(result) {
            cuType shouldBe CuType.RESOURCE
            role.shouldBeNull()
        }
    }

    @Test
    fun `androidToICalendar() with TYPE_RESOURCE and RELATIONSHIP_PERFORMER`() {
        val result = androidToICalendar(contentValuesOf(
            Attendees.ATTENDEE_TYPE to Attendees.TYPE_RESOURCE,
            Attendees.ATTENDEE_RELATIONSHIP to Attendees.RELATIONSHIP_PERFORMER
        ))

        assertSoftly(result) {
            cuType shouldBe CuType.ROOM
            role.shouldBeNull()
        }
    }

    @Test
    fun `androidToICalendar() with TYPE_RESOURCE and RELATIONSHIP_SPEAKER`() {
        val result = androidToICalendar(contentValuesOf(
            Attendees.ATTENDEE_TYPE to Attendees.TYPE_RESOURCE,
            Attendees.ATTENDEE_RELATIONSHIP to Attendees.RELATIONSHIP_SPEAKER
        ))

        assertSoftly(result) {
            cuType shouldBe CuType.RESOURCE
            role shouldBe Role.CHAIR
        }
    }

    @Test
    fun `androidToICalendar() with TYPE_RESOURCE and RELATIONSHIP_NONE`() {
        val result = androidToICalendar(contentValuesOf(
            Attendees.ATTENDEE_TYPE to Attendees.TYPE_RESOURCE,
            Attendees.ATTENDEE_RELATIONSHIP to Attendees.RELATIONSHIP_NONE
        ))

        assertSoftly(result) {
            cuType shouldBe CuType.RESOURCE
            role.shouldBeNull()
        }
    }


    @Test
    fun `iCalendarToAndroid() with no CUTYPE and no ROLE`() {
        val result = iCalendarToAndroid(Attendee("mailto:attendee@example.com"))

        result shouldBe contentValuesOf(
            Attendees.ATTENDEE_TYPE to Attendees.TYPE_REQUIRED,
            Attendees.ATTENDEE_RELATIONSHIP to Attendees.RELATIONSHIP_ATTENDEE
        )
    }

    @Test
    fun `iCalendarToAndroid() with no CUTYPE and ROLE=CHAIR`() {
        val result = iCalendarToAndroid(
            Attendee("mailto:attendee@example.com")
                .add(Role.CHAIR)
        )

        result shouldBe contentValuesOf(
            Attendees.ATTENDEE_TYPE to Attendees.TYPE_REQUIRED,
            Attendees.ATTENDEE_RELATIONSHIP to Attendees.RELATIONSHIP_SPEAKER
        )
    }

    @Test
    fun `iCalendarToAndroid() with no CUTYPE and ROLE=REQ-PARTICIPANT`() {
        val result = iCalendarToAndroid(
            Attendee("mailto:attendee@example.com")
                .add(Role.REQ_PARTICIPANT)
        )

        result shouldBe contentValuesOf(
            Attendees.ATTENDEE_TYPE to Attendees.TYPE_REQUIRED,
            Attendees.ATTENDEE_RELATIONSHIP to Attendees.RELATIONSHIP_ATTENDEE
        )
    }

    @Test
    fun `iCalendarToAndroid() with no CUTYPE and ROLE=OPT-PARTICIPANT`() {
        val result = iCalendarToAndroid(
            Attendee("mailto:attendee@example.com")
                .add(Role.OPT_PARTICIPANT)
        )

        result shouldBe contentValuesOf(
            Attendees.ATTENDEE_TYPE to Attendees.TYPE_OPTIONAL,
            Attendees.ATTENDEE_RELATIONSHIP to Attendees.RELATIONSHIP_ATTENDEE
        )
    }

    @Test
    fun `iCalendarToAndroid() with no CUTYPE and ROLE=NON-PARTICIPANT`() {
        val result = iCalendarToAndroid(
            Attendee("mailto:attendee@example.com")
                .add(Role.NON_PARTICIPANT)
        )

        result shouldBe contentValuesOf(
            Attendees.ATTENDEE_TYPE to Attendees.TYPE_NONE,
            Attendees.ATTENDEE_RELATIONSHIP to Attendees.RELATIONSHIP_ATTENDEE
        )
    }

    @Test
    fun `iCalendarToAndroid() with no CUTYPE and custom ROLE`() {
        val result = iCalendarToAndroid(
            Attendee("mailto:attendee@example.com")
                .add(RoleFancy)
        )

        result shouldBe contentValuesOf(
            Attendees.ATTENDEE_TYPE to Attendees.TYPE_REQUIRED,
            Attendees.ATTENDEE_RELATIONSHIP to Attendees.RELATIONSHIP_ATTENDEE
        )
    }


    @Test
    fun `iCalendarToAndroid() with CUTYPE=INDIVIDUAL and no ROLE`() {
        val result = iCalendarToAndroid(
            Attendee("mailto:attendee@example.com")
                .add(CuType.INDIVIDUAL)
        )

        result shouldBe contentValuesOf(
            Attendees.ATTENDEE_TYPE to Attendees.TYPE_REQUIRED,
            Attendees.ATTENDEE_RELATIONSHIP to Attendees.RELATIONSHIP_ATTENDEE
        )
    }

    @Test
    fun `iCalendarToAndroid() with CUTYPE=INDIVIDUAL and ROLE=CHAIR`() {
        val result = iCalendarToAndroid(
            Attendee("mailto:attendee@example.com")
                .add<Attendee>(CuType.INDIVIDUAL)
                .add(Role.CHAIR)
        )

        result shouldBe contentValuesOf(
            Attendees.ATTENDEE_TYPE to Attendees.TYPE_REQUIRED,
            Attendees.ATTENDEE_RELATIONSHIP to Attendees.RELATIONSHIP_SPEAKER
        )
    }

    @Test
    fun `iCalendarToAndroid() with CUTYPE=INDIVIDUAL and ROLE=REQ-PARTICIPANT`() {
        val result = iCalendarToAndroid(
            Attendee("mailto:attendee@example.com")
                .add<Attendee>(CuType.INDIVIDUAL)
                .add(Role.REQ_PARTICIPANT)
        )

        result shouldBe contentValuesOf(
            Attendees.ATTENDEE_TYPE to Attendees.TYPE_REQUIRED,
            Attendees.ATTENDEE_RELATIONSHIP to Attendees.RELATIONSHIP_ATTENDEE
        )
    }

    @Test
    fun `iCalendarToAndroid() with CUTYPE=INDIVIDUAL and ROLE=OPT-PARTICIPANT`() {
        val result = iCalendarToAndroid(
            Attendee("mailto:attendee@example.com")
                .add<Attendee>(CuType.INDIVIDUAL)
                .add(Role.OPT_PARTICIPANT)
        )

        result shouldBe contentValuesOf(
            Attendees.ATTENDEE_TYPE to Attendees.TYPE_OPTIONAL,
            Attendees.ATTENDEE_RELATIONSHIP to Attendees.RELATIONSHIP_ATTENDEE
        )
    }

    @Test
    fun `iCalendarToAndroid() with CUTYPE=INDIVIDUAL and ROLE=NON-PARTICIPANT`() {
        val result = iCalendarToAndroid(
            Attendee("mailto:attendee@example.com")
                .add<Attendee>(CuType.INDIVIDUAL)
                .add(Role.NON_PARTICIPANT)
        )

        result shouldBe contentValuesOf(
            Attendees.ATTENDEE_TYPE to Attendees.TYPE_NONE,
            Attendees.ATTENDEE_RELATIONSHIP to Attendees.RELATIONSHIP_ATTENDEE
        )
    }

    @Test
    fun `iCalendarToAndroid() with CUTYPE=INDIVIDUAL and custom ROLE`() {
        val result = iCalendarToAndroid(
            Attendee("mailto:attendee@example.com")
                .add<Attendee>(CuType.INDIVIDUAL)
                .add(RoleFancy)
        )

        result shouldBe contentValuesOf(
            Attendees.ATTENDEE_TYPE to Attendees.TYPE_REQUIRED,
            Attendees.ATTENDEE_RELATIONSHIP to Attendees.RELATIONSHIP_ATTENDEE
        )
    }


    @Test
    fun `iCalendarToAndroid() with CUTYPE=UNKNOWN and no ROLE`() {
        val result = iCalendarToAndroid(
            Attendee("mailto:attendee@example.com")
                .add(CuType.UNKNOWN)
        )

        result shouldBe contentValuesOf(
            Attendees.ATTENDEE_TYPE to Attendees.TYPE_REQUIRED,
            Attendees.ATTENDEE_RELATIONSHIP to Attendees.RELATIONSHIP_NONE
        )
    }

    @Test
    fun `iCalendarToAndroid() with CUTYPE=UNKNOWN and ROLE=CHAIR`() {
        val result = iCalendarToAndroid(
            Attendee("mailto:attendee@example.com")
                .add<Attendee>(CuType.UNKNOWN)
                .add(Role.CHAIR)
        )

        result shouldBe contentValuesOf(
            Attendees.ATTENDEE_TYPE to Attendees.TYPE_REQUIRED,
            Attendees.ATTENDEE_RELATIONSHIP to Attendees.RELATIONSHIP_SPEAKER
        )
    }

    @Test
    fun `iCalendarToAndroid() with CUTYPE=UNKNOWN and ROLE=REQ-PARTICIPANT`() {
        val result = iCalendarToAndroid(
            Attendee("mailto:attendee@example.com")
                .add<Attendee>(CuType.UNKNOWN)
                .add(Role.REQ_PARTICIPANT)
        )

        result shouldBe contentValuesOf(
            Attendees.ATTENDEE_TYPE to Attendees.TYPE_REQUIRED,
            Attendees.ATTENDEE_RELATIONSHIP to Attendees.RELATIONSHIP_NONE
        )
    }

    @Test
    fun `iCalendarToAndroid() with CUTYPE=UNKNOWN and ROLE=OPT-PARTICIPANT`() {
        val result = iCalendarToAndroid(
            Attendee("mailto:attendee@example.com")
                .add<Attendee>(CuType.UNKNOWN)
                .add<Attendee>(Role.OPT_PARTICIPANT)
        )

        result shouldBe contentValuesOf(
            Attendees.ATTENDEE_TYPE to Attendees.TYPE_OPTIONAL,
            Attendees.ATTENDEE_RELATIONSHIP to Attendees.RELATIONSHIP_NONE
        )
    }

    @Test
    fun `iCalendarToAndroid() with CUTYPE=UNKNOWN and ROLE=NON-PARTICIPANT`() {
        val result = iCalendarToAndroid(
            Attendee("mailto:attendee@example.com")
                .add<Attendee>(CuType.UNKNOWN)
                .add(Role.NON_PARTICIPANT)
        )

        result shouldBe contentValuesOf(
            Attendees.ATTENDEE_TYPE to Attendees.TYPE_NONE,
            Attendees.ATTENDEE_RELATIONSHIP to Attendees.RELATIONSHIP_NONE
        )
    }

    @Test
    fun `iCalendarToAndroid() with CUTYPE=UNKNOWN and custom ROLE`() {
        val result = iCalendarToAndroid(
            Attendee("mailto:attendee@example.com")
                .add<Attendee>(CuType.UNKNOWN)
                .add(RoleFancy)
        )

        result shouldBe contentValuesOf(
            Attendees.ATTENDEE_TYPE to Attendees.TYPE_REQUIRED,
            Attendees.ATTENDEE_RELATIONSHIP to Attendees.RELATIONSHIP_NONE
        )
    }


    @Test
    fun `iCalendarToAndroid() with CUTYPE=GROUP and no ROLE`() {
        val result = iCalendarToAndroid(
            Attendee("mailto:attendee@example.com")
                .add(CuType.GROUP)
        )

        result shouldBe contentValuesOf(
            Attendees.ATTENDEE_TYPE to Attendees.TYPE_REQUIRED,
            Attendees.ATTENDEE_RELATIONSHIP to Attendees.RELATIONSHIP_PERFORMER
        )
    }

    @Test
    fun `iCalendarToAndroid() with CUTYPE=GROUP and ROLE=CHAIR`() {
        val result = iCalendarToAndroid(
            Attendee("mailto:attendee@example.com")
                .add<Attendee>(CuType.GROUP)
                .add(Role.CHAIR)
        )

        result shouldBe contentValuesOf(
            Attendees.ATTENDEE_TYPE to Attendees.TYPE_REQUIRED,
            Attendees.ATTENDEE_RELATIONSHIP to Attendees.RELATIONSHIP_SPEAKER
        )
    }

    @Test
    fun `iCalendarToAndroid() with CUTYPE=GROUP and ROLE=REQ-PARTICIPANT`() {
        val result = iCalendarToAndroid(
            Attendee("mailto:attendee@example.com")
                .add<Attendee>(CuType.GROUP)
                .add(Role.REQ_PARTICIPANT)
        )

        result shouldBe contentValuesOf(
            Attendees.ATTENDEE_TYPE to Attendees.TYPE_REQUIRED,
            Attendees.ATTENDEE_RELATIONSHIP to Attendees.RELATIONSHIP_PERFORMER
        )
    }

    @Test
    fun `iCalendarToAndroid() with CUTYPE=GROUP and ROLE=OPT-PARTICIPANT`() {
        val result = iCalendarToAndroid(
            Attendee("mailto:attendee@example.com")
                .add<Attendee>(CuType.GROUP)
                .add(Role.OPT_PARTICIPANT)
        )

        result shouldBe contentValuesOf(
            Attendees.ATTENDEE_TYPE to Attendees.TYPE_OPTIONAL,
            Attendees.ATTENDEE_RELATIONSHIP to Attendees.RELATIONSHIP_PERFORMER
        )
    }

    @Test
    fun `iCalendarToAndroid() with CUTYPE=GROUP and ROLE=NON-PARTICIPANT`() {
        val result = iCalendarToAndroid(
            Attendee("mailto:attendee@example.com")
                .add<Attendee>(CuType.GROUP)
                .add(Role.NON_PARTICIPANT)
        )

        result shouldBe contentValuesOf(
            Attendees.ATTENDEE_TYPE to Attendees.TYPE_NONE,
            Attendees.ATTENDEE_RELATIONSHIP to Attendees.RELATIONSHIP_PERFORMER
        )
    }

    @Test
    fun `iCalendarToAndroid() with CUTYPE=GROUP and custom ROLE`() {
        val result = iCalendarToAndroid(
            Attendee("mailto:attendee@example.com")
                .add<Attendee>(CuType.GROUP)
                .add(RoleFancy)
        )

        result shouldBe contentValuesOf(
            Attendees.ATTENDEE_TYPE to Attendees.TYPE_REQUIRED,
            Attendees.ATTENDEE_RELATIONSHIP to Attendees.RELATIONSHIP_PERFORMER
        )
    }


    @Test
    fun `iCalendarToAndroid() with CUTYPE=RESOURCE and no ROLE`() {
        val result = iCalendarToAndroid(
            Attendee("mailto:attendee@example.com")
                .add(CuType.RESOURCE)
        )

        result shouldBe contentValuesOf(
            Attendees.ATTENDEE_TYPE to Attendees.TYPE_RESOURCE,
            Attendees.ATTENDEE_RELATIONSHIP to Attendees.RELATIONSHIP_NONE
        )
    }

    @Test
    fun `iCalendarToAndroid() with CUTYPE=RESOURCE and ROLE=CHAIR`() {
        val result = iCalendarToAndroid(
            Attendee("mailto:attendee@example.com")
                .add<Attendee>(CuType.RESOURCE)
                .add(Role.CHAIR)
        )

        result shouldBe contentValuesOf(
            Attendees.ATTENDEE_TYPE to Attendees.TYPE_RESOURCE,
            Attendees.ATTENDEE_RELATIONSHIP to Attendees.RELATIONSHIP_SPEAKER
        )
    }

    @Test
    fun `iCalendarToAndroid() with CUTYPE=RESOURCE and ROLE=REQ-PARTICIPANT`() {
        val result = iCalendarToAndroid(
            Attendee("mailto:attendee@example.com")
                .add<Attendee>(CuType.RESOURCE)
                .add(Role.REQ_PARTICIPANT)
        )

        result shouldBe contentValuesOf(
            Attendees.ATTENDEE_TYPE to Attendees.TYPE_RESOURCE,
            Attendees.ATTENDEE_RELATIONSHIP to Attendees.RELATIONSHIP_NONE
        )
    }

    @Test
    fun `iCalendarToAndroid() with CUTYPE=RESOURCE and ROLE=OPT-PARTICIPANT`() {
        val result = iCalendarToAndroid(
            Attendee("mailto:attendee@example.com")
                .add<Attendee>(CuType.RESOURCE)
                .add(Role.OPT_PARTICIPANT)
        )

        result shouldBe contentValuesOf(
            Attendees.ATTENDEE_TYPE to Attendees.TYPE_RESOURCE,
            Attendees.ATTENDEE_RELATIONSHIP to Attendees.RELATIONSHIP_NONE
        )
    }

    @Test
    fun `iCalendarToAndroid() with CUTYPE=RESOURCE and ROLE=NON-PARTICIPANT`() {
        val result = iCalendarToAndroid(
            Attendee("mailto:attendee@example.com")
                .add<Attendee>(CuType.RESOURCE)
                .add(Role.NON_PARTICIPANT)
        )

        result shouldBe contentValuesOf(
            Attendees.ATTENDEE_TYPE to Attendees.TYPE_RESOURCE,
            Attendees.ATTENDEE_RELATIONSHIP to Attendees.RELATIONSHIP_NONE
        )
    }

    @Test
    fun `iCalendarToAndroid() with CUTYPE=RESOURCE and custom ROLE`() {
        val result = iCalendarToAndroid(
            Attendee("mailto:attendee@example.com")
                .add<Attendee>(CuType.RESOURCE)
                .add(RoleFancy)
        )

        result shouldBe contentValuesOf(
            Attendees.ATTENDEE_TYPE to Attendees.TYPE_RESOURCE,
            Attendees.ATTENDEE_RELATIONSHIP to Attendees.RELATIONSHIP_NONE
        )
    }


    @Test
    fun `iCalendarToAndroid() with CUTYPE=ROOM and no ROLE`() {
        val result = iCalendarToAndroid(
            Attendee("mailto:attendee@example.com")
                .add(CuType.ROOM)
        )

        result shouldBe contentValuesOf(
            Attendees.ATTENDEE_TYPE to Attendees.TYPE_RESOURCE,
            Attendees.ATTENDEE_RELATIONSHIP to Attendees.RELATIONSHIP_PERFORMER
        )
    }

    @Test
    fun `iCalendarToAndroid() with CUTYPE=ROOM and ROLE=CHAIR`() {
        val result = iCalendarToAndroid(
            Attendee("mailto:attendee@example.com")
                .add<Attendee>(CuType.ROOM)
                .add(Role.CHAIR)
        )

        result shouldBe contentValuesOf(
            Attendees.ATTENDEE_TYPE to Attendees.TYPE_RESOURCE,
            Attendees.ATTENDEE_RELATIONSHIP to Attendees.RELATIONSHIP_PERFORMER
        )
    }

    @Test
    fun `iCalendarToAndroid() with CUTYPE=ROOM and ROLE=REQ-PARTICIPANT`() {
        val result = iCalendarToAndroid(
            Attendee("mailto:attendee@example.com")
                .add<Attendee>(CuType.ROOM)
                .add(Role.REQ_PARTICIPANT)
        )

        result shouldBe contentValuesOf(
            Attendees.ATTENDEE_TYPE to Attendees.TYPE_RESOURCE,
            Attendees.ATTENDEE_RELATIONSHIP to Attendees.RELATIONSHIP_PERFORMER
        )
    }

    @Test
    fun `iCalendarToAndroid() with CUTYPE=ROOM and ROLE=OPT-PARTICIPANT`() {
        val result = iCalendarToAndroid(
            Attendee("mailto:attendee@example.com")
                .add<Attendee>(CuType.ROOM)
                .add(Role.OPT_PARTICIPANT)
        )

        result shouldBe contentValuesOf(
            Attendees.ATTENDEE_TYPE to Attendees.TYPE_RESOURCE,
            Attendees.ATTENDEE_RELATIONSHIP to Attendees.RELATIONSHIP_PERFORMER
        )
    }

    @Test
    fun `iCalendarToAndroid() with CUTYPE=ROOM and ROLE=NON-PARTICIPANT`() {
        val result = iCalendarToAndroid(
            Attendee("mailto:attendee@example.com")
                .add<Attendee>(CuType.ROOM)
                .add(Role.NON_PARTICIPANT)
        )

        result shouldBe contentValuesOf(
            Attendees.ATTENDEE_TYPE to Attendees.TYPE_RESOURCE,
            Attendees.ATTENDEE_RELATIONSHIP to Attendees.RELATIONSHIP_PERFORMER
        )
    }

    @Test
    fun `iCalendarToAndroid() with CUTYPE=ROOM and custom ROLE`() {
        val result = iCalendarToAndroid(
            Attendee("mailto:attendee@example.com")
                .add<Attendee>(CuType.ROOM)
                .add(RoleFancy)
        )

        result shouldBe contentValuesOf(
            Attendees.ATTENDEE_TYPE to Attendees.TYPE_RESOURCE,
            Attendees.ATTENDEE_RELATIONSHIP to Attendees.RELATIONSHIP_PERFORMER
        )
    }


    @Test
    fun `iCalendarToAndroid() with custom CUTYPE and no ROLE`() {
        val result = iCalendarToAndroid(
            Attendee("mailto:attendee@example.com")
                .add(CuTypeFancy)
        )

        result shouldBe contentValuesOf(
            Attendees.ATTENDEE_TYPE to Attendees.TYPE_REQUIRED,
            Attendees.ATTENDEE_RELATIONSHIP to Attendees.RELATIONSHIP_ATTENDEE
        )
    }

    @Test
    fun `iCalendarToAndroid() with custom CUTYPE and ROLE=CHAIR`() {
        val result = iCalendarToAndroid(
            Attendee("mailto:attendee@example.com")
                .add<Attendee>(CuTypeFancy)
                .add(Role.CHAIR)
        )

        result shouldBe contentValuesOf(
            Attendees.ATTENDEE_TYPE to Attendees.TYPE_REQUIRED,
            Attendees.ATTENDEE_RELATIONSHIP to Attendees.RELATIONSHIP_SPEAKER
        )
    }

    @Test
    fun `iCalendarToAndroid() with custom CUTYPE and ROLE=REQ-PARTICIPANT`() {
        val result = iCalendarToAndroid(
            Attendee("mailto:attendee@example.com")
                .add<Attendee>(CuTypeFancy)
                .add<Attendee>(Role.REQ_PARTICIPANT)
        )

        result shouldBe contentValuesOf(
            Attendees.ATTENDEE_TYPE to Attendees.TYPE_REQUIRED,
            Attendees.ATTENDEE_RELATIONSHIP to Attendees.RELATIONSHIP_ATTENDEE
        )
    }

    @Test
    fun `iCalendarToAndroid() with custom CUTYPE and ROLE=OPT-PARTICIPANT`() {
        val result = iCalendarToAndroid(
            Attendee("mailto:attendee@example.com")
                .add<Attendee>(CuTypeFancy)
                .add(Role.OPT_PARTICIPANT)
        )

        result shouldBe contentValuesOf(
            Attendees.ATTENDEE_TYPE to Attendees.TYPE_OPTIONAL,
            Attendees.ATTENDEE_RELATIONSHIP to Attendees.RELATIONSHIP_ATTENDEE
        )
    }

    @Test
    fun `iCalendarToAndroid() with custom CUTYPE and ROLE=NON-PARTICIPANT`() {
        val result = iCalendarToAndroid(
            Attendee("mailto:attendee@example.com")
                .add<Attendee>(CuTypeFancy)
                .add(Role.NON_PARTICIPANT)
        )

        result shouldBe contentValuesOf(
            Attendees.ATTENDEE_TYPE to Attendees.TYPE_NONE,
            Attendees.ATTENDEE_RELATIONSHIP to Attendees.RELATIONSHIP_ATTENDEE
        )
    }

    @Test
    fun `iCalendarToAndroid() with custom CUTYPE and custom ROLE`() {
        val result = iCalendarToAndroid(
            Attendee("mailto:attendee@example.com")
                .add<Attendee>(CuTypeFancy)
                .add(RoleFancy)
        )

        result shouldBe contentValuesOf(
            Attendees.ATTENDEE_TYPE to Attendees.TYPE_REQUIRED,
            Attendees.ATTENDEE_RELATIONSHIP to Attendees.RELATIONSHIP_ATTENDEE
        )
    }


    @Test
    fun `iCalendarToAndroid() maps organizer to RELATIONSHIP_ORGANIZER`() {
        val result = iCalendarToAndroid(Attendee("mailto:$DEFAULT_ORGANIZER"))

        result should containColumnsOf(contentValuesOf(
            Attendees.ATTENDEE_RELATIONSHIP to Attendees.RELATIONSHIP_ORGANIZER
        ))
    }



    // helpers

    private fun iCalendarToAndroid(attendee: Attendee, organizer: String = DEFAULT_ORGANIZER) =
        ContentValues().also { AttendeeMappings.iCalendarToAndroid(attendee, it, organizer) }

    private fun androidToICalendar(values: ContentValues) =
        Attendee().also { AttendeeMappings.androidToICalendar(values, it) }

}

private val Attendee.cuType: CuType?
    get() = getParameter<CuType>(Parameter.CUTYPE).getOrNull()

private val Attendee.role: Role?
    get() = getParameter<Role>(Parameter.ROLE).getOrNull()
