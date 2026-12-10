/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.mapping.calendar

import android.content.ContentValues
import android.provider.CalendarContract.Attendees
import io.kotest.matchers.nulls.shouldBeNull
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
    fun `androidToICalendar() maps TYPE_REQUIRED and RELATIONSHIP_ATTENDEE`() {
        testAndroidToICalendar(ContentValues().apply {
            put(Attendees.ATTENDEE_TYPE, Attendees.TYPE_REQUIRED)
            put(Attendees.ATTENDEE_RELATIONSHIP, Attendees.RELATIONSHIP_ATTENDEE)
        }) {
            cuType.shouldBeNull()
            role.shouldBeNull()
        }
    }

    @Test
    fun `androidToICalendar() maps TYPE_REQUIRED and RELATIONSHIP_ORGANIZER`() {
        testAndroidToICalendar(ContentValues().apply {
            put(Attendees.ATTENDEE_TYPE, Attendees.TYPE_REQUIRED)
            put(Attendees.ATTENDEE_RELATIONSHIP, Attendees.RELATIONSHIP_ORGANIZER)
        }) {
            cuType.shouldBeNull()
            role.shouldBeNull()
        }
    }

    @Test
    fun `androidToICalendar() maps TYPE_REQUIRED and RELATIONSHIP_PERFORMER`() {
        testAndroidToICalendar(ContentValues().apply {
            put(Attendees.ATTENDEE_TYPE, Attendees.TYPE_REQUIRED)
            put(Attendees.ATTENDEE_RELATIONSHIP, Attendees.RELATIONSHIP_PERFORMER)
        }) {
            cuType shouldBe CuType.GROUP
            role.shouldBeNull()
        }
    }

    @Test
    fun `androidToICalendar() maps TYPE_REQUIRED and RELATIONSHIP_SPEAKER`() {
        testAndroidToICalendar(ContentValues().apply {
            put(Attendees.ATTENDEE_TYPE, Attendees.TYPE_REQUIRED)
            put(Attendees.ATTENDEE_RELATIONSHIP, Attendees.RELATIONSHIP_SPEAKER)
        }) {
            cuType.shouldBeNull()
            role shouldBe Role.CHAIR
        }
    }

    @Test
    fun `androidToICalendar() maps TYPE_REQUIRED and RELATIONSHIP_NONE`() {
        testAndroidToICalendar(ContentValues().apply {
            put(Attendees.ATTENDEE_TYPE, Attendees.TYPE_REQUIRED)
            put(Attendees.ATTENDEE_RELATIONSHIP, Attendees.RELATIONSHIP_NONE)
        }) {
            cuType shouldBe CuType.UNKNOWN
            role.shouldBeNull()
        }
    }


    @Test
    fun `androidToICalendar() maps TYPE_OPTIONAL and RELATIONSHIP_ATTENDEE`() {
        testAndroidToICalendar(ContentValues().apply {
            put(Attendees.ATTENDEE_TYPE, Attendees.TYPE_OPTIONAL)
            put(Attendees.ATTENDEE_RELATIONSHIP, Attendees.RELATIONSHIP_ATTENDEE)
        }) {
            cuType.shouldBeNull()
            role shouldBe Role.OPT_PARTICIPANT
        }
    }

    @Test
    fun `androidToICalendar() maps TYPE_OPTIONAL and RELATIONSHIP_ORGANIZER`() {
        testAndroidToICalendar(ContentValues().apply {
            put(Attendees.ATTENDEE_TYPE, Attendees.TYPE_OPTIONAL)
            put(Attendees.ATTENDEE_RELATIONSHIP, Attendees.RELATIONSHIP_ORGANIZER)
        }) {
            cuType.shouldBeNull()
            role shouldBe Role.OPT_PARTICIPANT
        }
    }

    @Test
    fun `androidToICalendar() maps TYPE_OPTIONAL and RELATIONSHIP_PERFORMER`() {
        testAndroidToICalendar(ContentValues().apply {
            put(Attendees.ATTENDEE_TYPE, Attendees.TYPE_OPTIONAL)
            put(Attendees.ATTENDEE_RELATIONSHIP, Attendees.RELATIONSHIP_PERFORMER)
        }) {
            cuType shouldBe CuType.GROUP
            role shouldBe Role.OPT_PARTICIPANT
        }
    }

    @Test
    fun `androidToICalendar() maps TYPE_OPTIONAL and RELATIONSHIP_SPEAKER`() {
        testAndroidToICalendar(ContentValues().apply {
            put(Attendees.ATTENDEE_TYPE, Attendees.TYPE_OPTIONAL)
            put(Attendees.ATTENDEE_RELATIONSHIP, Attendees.RELATIONSHIP_SPEAKER)
        }) {
            cuType.shouldBeNull()
            role shouldBe Role.CHAIR
        }
    }

    @Test
    fun `androidToICalendar() maps TYPE_OPTIONAL and RELATIONSHIP_NONE`() {
        testAndroidToICalendar(ContentValues().apply {
            put(Attendees.ATTENDEE_TYPE, Attendees.TYPE_OPTIONAL)
            put(Attendees.ATTENDEE_RELATIONSHIP, Attendees.RELATIONSHIP_NONE)
        }) {
            cuType shouldBe CuType.UNKNOWN
            role shouldBe Role.OPT_PARTICIPANT
        }
    }


    @Test
    fun `androidToICalendar() maps TYPE_NONE and RELATIONSHIP_ATTENDEE`() {
        testAndroidToICalendar(ContentValues().apply {
            put(Attendees.ATTENDEE_TYPE, Attendees.TYPE_NONE)
            put(Attendees.ATTENDEE_RELATIONSHIP, Attendees.RELATIONSHIP_ATTENDEE)
        }) {
            cuType.shouldBeNull()
            role.shouldBeNull()
        }
    }

    @Test
    fun `androidToICalendar() maps TYPE_NONE and RELATIONSHIP_ORGANIZER`() {
        testAndroidToICalendar(ContentValues().apply {
            put(Attendees.ATTENDEE_TYPE, Attendees.TYPE_NONE)
            put(Attendees.ATTENDEE_RELATIONSHIP, Attendees.RELATIONSHIP_ORGANIZER)
        }) {
            cuType.shouldBeNull()
            role.shouldBeNull()
        }
    }

    @Test
    fun `androidToICalendar() maps TYPE_NONE and RELATIONSHIP_PERFORMER`() {
        testAndroidToICalendar(ContentValues().apply {
            put(Attendees.ATTENDEE_TYPE, Attendees.TYPE_NONE)
            put(Attendees.ATTENDEE_RELATIONSHIP, Attendees.RELATIONSHIP_PERFORMER)
        }) {
            cuType shouldBe CuType.GROUP
            role.shouldBeNull()
        }
    }

    @Test
    fun `androidToICalendar() maps TYPE_NONE and RELATIONSHIP_SPEAKER`() {
        testAndroidToICalendar(ContentValues().apply {
            put(Attendees.ATTENDEE_TYPE, Attendees.TYPE_NONE)
            put(Attendees.ATTENDEE_RELATIONSHIP, Attendees.RELATIONSHIP_SPEAKER)
        }) {
            cuType.shouldBeNull()
            role shouldBe Role.CHAIR
        }
    }

    @Test
    fun `androidToICalendar() maps TYPE_NONE and RELATIONSHIP_NONE`() {
        testAndroidToICalendar(ContentValues().apply {
            put(Attendees.ATTENDEE_TYPE, Attendees.TYPE_NONE)
            put(Attendees.ATTENDEE_RELATIONSHIP, Attendees.RELATIONSHIP_NONE)
        }) {
            cuType shouldBe CuType.UNKNOWN
            role.shouldBeNull()
        }
    }


    @Test
    fun `androidToICalendar() maps TYPE_RESOURCE and RELATIONSHIP_ATTENDEE`() {
        testAndroidToICalendar(ContentValues().apply {
            put(Attendees.ATTENDEE_TYPE, Attendees.TYPE_RESOURCE)
            put(Attendees.ATTENDEE_RELATIONSHIP, Attendees.RELATIONSHIP_ATTENDEE)
        }) {
            cuType shouldBe CuType.RESOURCE
            role.shouldBeNull()
        }
    }

    @Test
    fun `androidToICalendar() maps TYPE_RESOURCE and RELATIONSHIP_ORGANIZER`() {
        testAndroidToICalendar(ContentValues().apply {
            put(Attendees.ATTENDEE_TYPE, Attendees.TYPE_RESOURCE)
            put(Attendees.ATTENDEE_RELATIONSHIP, Attendees.RELATIONSHIP_ORGANIZER)
        }) {
            cuType shouldBe CuType.RESOURCE
            role.shouldBeNull()
        }
    }

    @Test
    fun `androidToICalendar() maps TYPE_RESOURCE and RELATIONSHIP_PERFORMER`() {
        testAndroidToICalendar(ContentValues().apply {
            put(Attendees.ATTENDEE_TYPE, Attendees.TYPE_RESOURCE)
            put(Attendees.ATTENDEE_RELATIONSHIP, Attendees.RELATIONSHIP_PERFORMER)
        }) {
            cuType shouldBe CuType.ROOM
            role.shouldBeNull()
        }
    }

    @Test
    fun `androidToICalendar() maps TYPE_RESOURCE and RELATIONSHIP_SPEAKER`() {
        testAndroidToICalendar(ContentValues().apply {
            put(Attendees.ATTENDEE_TYPE, Attendees.TYPE_RESOURCE)
            put(Attendees.ATTENDEE_RELATIONSHIP, Attendees.RELATIONSHIP_SPEAKER)
        }) {
            cuType shouldBe CuType.RESOURCE
            role shouldBe Role.CHAIR
        }
    }

    @Test
    fun `androidToICalendar() maps TYPE_RESOURCE and RELATIONSHIP_NONE`() {
        testAndroidToICalendar(ContentValues().apply {
            put(Attendees.ATTENDEE_TYPE, Attendees.TYPE_RESOURCE)
            put(Attendees.ATTENDEE_RELATIONSHIP, Attendees.RELATIONSHIP_NONE)
        }) {
            cuType shouldBe CuType.RESOURCE
            role.shouldBeNull()
        }
    }


    @Test
    fun `iCalendarToAndroid() maps no CUTYPE and no ROLE`() {
        testICalendarToAndroid(Attendee("mailto:attendee@example.com")) {
            getAsInteger(Attendees.ATTENDEE_TYPE) shouldBe Attendees.TYPE_REQUIRED
            getAsInteger(Attendees.ATTENDEE_RELATIONSHIP) shouldBe Attendees.RELATIONSHIP_ATTENDEE
        }
    }

    @Test
    fun `iCalendarToAndroid() maps no CUTYPE and ROLE=CHAIR`() {
        testICalendarToAndroid(
            Attendee("mailto:attendee@example.com")
                .add(Role.CHAIR)
        ) {
            getAsInteger(Attendees.ATTENDEE_TYPE) shouldBe Attendees.TYPE_REQUIRED
            getAsInteger(Attendees.ATTENDEE_RELATIONSHIP) shouldBe Attendees.RELATIONSHIP_SPEAKER
        }
    }

    @Test
    fun `iCalendarToAndroid() maps no CUTYPE and ROLE=REQ-PARTICIPANT`() {
        testICalendarToAndroid(
            Attendee("mailto:attendee@example.com")
                .add(Role.REQ_PARTICIPANT)
        ) {
            getAsInteger(Attendees.ATTENDEE_TYPE) shouldBe Attendees.TYPE_REQUIRED
            getAsInteger(Attendees.ATTENDEE_RELATIONSHIP) shouldBe Attendees.RELATIONSHIP_ATTENDEE
        }
    }

    @Test
    fun `iCalendarToAndroid() maps no CUTYPE and ROLE=OPT-PARTICIPANT`() {
        testICalendarToAndroid(
            Attendee("mailto:attendee@example.com")
                .add(Role.OPT_PARTICIPANT)
        ) {
            getAsInteger(Attendees.ATTENDEE_TYPE) shouldBe Attendees.TYPE_OPTIONAL
            getAsInteger(Attendees.ATTENDEE_RELATIONSHIP) shouldBe Attendees.RELATIONSHIP_ATTENDEE
        }
    }

    @Test
    fun `iCalendarToAndroid() maps no CUTYPE and ROLE=NON-PARTICIPANT`() {
        testICalendarToAndroid(
            Attendee("mailto:attendee@example.com")
                .add(Role.NON_PARTICIPANT)
        ) {
            getAsInteger(Attendees.ATTENDEE_TYPE) shouldBe Attendees.TYPE_NONE
            getAsInteger(Attendees.ATTENDEE_RELATIONSHIP) shouldBe Attendees.RELATIONSHIP_ATTENDEE
        }
    }

    @Test
    fun `iCalendarToAndroid() maps no CUTYPE and ROLE=X-FANCY`() {
        testICalendarToAndroid(
            Attendee("mailto:attendee@example.com")
                .add(RoleFancy)
        ) {
            getAsInteger(Attendees.ATTENDEE_TYPE) shouldBe Attendees.TYPE_REQUIRED
            getAsInteger(Attendees.ATTENDEE_RELATIONSHIP) shouldBe Attendees.RELATIONSHIP_ATTENDEE
        }
    }


    @Test
    fun `iCalendarToAndroid() maps CUTYPE=INDIVIDUAL and no ROLE`() {
        testICalendarToAndroid(
            Attendee("mailto:attendee@example.com")
                .add(CuType.INDIVIDUAL)
        ) {
            getAsInteger(Attendees.ATTENDEE_TYPE) shouldBe Attendees.TYPE_REQUIRED
            getAsInteger(Attendees.ATTENDEE_RELATIONSHIP) shouldBe Attendees.RELATIONSHIP_ATTENDEE
        }
    }

    @Test
    fun `iCalendarToAndroid() maps CUTYPE=INDIVIDUAL and ROLE=CHAIR`() {
        testICalendarToAndroid(
            Attendee("mailto:attendee@example.com")
                .add<Attendee>(CuType.INDIVIDUAL)
                .add(Role.CHAIR)
        ) {
            getAsInteger(Attendees.ATTENDEE_TYPE) shouldBe Attendees.TYPE_REQUIRED
            getAsInteger(Attendees.ATTENDEE_RELATIONSHIP) shouldBe Attendees.RELATIONSHIP_SPEAKER
        }
    }

    @Test
    fun `iCalendarToAndroid() maps CUTYPE=INDIVIDUAL and ROLE=REQ-PARTICIPANT`() {
        testICalendarToAndroid(
            Attendee("mailto:attendee@example.com")
                .add<Attendee>(CuType.INDIVIDUAL)
                .add(Role.REQ_PARTICIPANT)
        ) {
            getAsInteger(Attendees.ATTENDEE_TYPE) shouldBe Attendees.TYPE_REQUIRED
            getAsInteger(Attendees.ATTENDEE_RELATIONSHIP) shouldBe Attendees.RELATIONSHIP_ATTENDEE
        }
    }

    @Test
    fun `iCalendarToAndroid() maps CUTYPE=INDIVIDUAL and ROLE=OPT-PARTICIPANT`() {
        testICalendarToAndroid(
            Attendee("mailto:attendee@example.com")
                .add<Attendee>(CuType.INDIVIDUAL)
                .add(Role.OPT_PARTICIPANT)
        ) {
            getAsInteger(Attendees.ATTENDEE_TYPE) shouldBe Attendees.TYPE_OPTIONAL
            getAsInteger(Attendees.ATTENDEE_RELATIONSHIP) shouldBe Attendees.RELATIONSHIP_ATTENDEE
        }
    }

    @Test
    fun `iCalendarToAndroid() maps CUTYPE=INDIVIDUAL and ROLE=NON-PARTICIPANT`() {
        testICalendarToAndroid(
            Attendee("mailto:attendee@example.com")
                .add<Attendee>(CuType.INDIVIDUAL)
                .add(Role.NON_PARTICIPANT)
        ) {
            getAsInteger(Attendees.ATTENDEE_TYPE) shouldBe Attendees.TYPE_NONE
            getAsInteger(Attendees.ATTENDEE_RELATIONSHIP) shouldBe Attendees.RELATIONSHIP_ATTENDEE
        }
    }

    @Test
    fun `iCalendarToAndroid() maps CUTYPE=INDIVIDUAL and ROLE=X-FANCY`() {
        testICalendarToAndroid(
            Attendee("mailto:attendee@example.com")
                .add<Attendee>(CuType.INDIVIDUAL)
                .add(RoleFancy)
        ) {
            getAsInteger(Attendees.ATTENDEE_TYPE) shouldBe Attendees.TYPE_REQUIRED
            getAsInteger(Attendees.ATTENDEE_RELATIONSHIP) shouldBe Attendees.RELATIONSHIP_ATTENDEE
        }
    }


    @Test
    fun `iCalendarToAndroid() maps CUTYPE=UNKNOWN and no ROLE`() {
        testICalendarToAndroid(
            Attendee("mailto:attendee@example.com")
                .add(CuType.UNKNOWN)
        ) {
            getAsInteger(Attendees.ATTENDEE_TYPE) shouldBe Attendees.TYPE_REQUIRED
            getAsInteger(Attendees.ATTENDEE_RELATIONSHIP) shouldBe Attendees.RELATIONSHIP_NONE
        }
    }

    @Test
    fun `iCalendarToAndroid() maps CUTYPE=UNKNOWN and ROLE=CHAIR`() {
        testICalendarToAndroid(
            Attendee("mailto:attendee@example.com")
                .add<Attendee>(CuType.UNKNOWN)
                .add(Role.CHAIR)
        ) {
            getAsInteger(Attendees.ATTENDEE_TYPE) shouldBe Attendees.TYPE_REQUIRED
            getAsInteger(Attendees.ATTENDEE_RELATIONSHIP) shouldBe Attendees.RELATIONSHIP_SPEAKER
        }
    }

    @Test
    fun `iCalendarToAndroid() maps CUTYPE=UNKNOWN and ROLE=REQ-PARTICIPANT`() {
        testICalendarToAndroid(
            Attendee("mailto:attendee@example.com")
                .add<Attendee>(CuType.UNKNOWN)
                .add(Role.REQ_PARTICIPANT)
        ) {
            getAsInteger(Attendees.ATTENDEE_TYPE) shouldBe Attendees.TYPE_REQUIRED
            getAsInteger(Attendees.ATTENDEE_RELATIONSHIP) shouldBe Attendees.RELATIONSHIP_NONE
        }
    }

    @Test
    fun `iCalendarToAndroid() maps CUTYPE=UNKNOWN and ROLE=OPT-PARTICIPANT`() {
        testICalendarToAndroid(
            Attendee("mailto:attendee@example.com")
                .add<Attendee>(CuType.UNKNOWN)
                .add<Attendee>(Role.OPT_PARTICIPANT)
        ) {
            getAsInteger(Attendees.ATTENDEE_TYPE) shouldBe Attendees.TYPE_OPTIONAL
            getAsInteger(Attendees.ATTENDEE_RELATIONSHIP) shouldBe Attendees.RELATIONSHIP_NONE
        }
    }

    @Test
    fun `iCalendarToAndroid() maps CUTYPE=UNKNOWN and ROLE=NON-PARTICIPANT`() {
        testICalendarToAndroid(
            Attendee("mailto:attendee@example.com")
                .add<Attendee>(CuType.UNKNOWN)
                .add(Role.NON_PARTICIPANT)
        ) {
            getAsInteger(Attendees.ATTENDEE_TYPE) shouldBe Attendees.TYPE_NONE
            getAsInteger(Attendees.ATTENDEE_RELATIONSHIP) shouldBe Attendees.RELATIONSHIP_NONE
        }
    }

    @Test
    fun `iCalendarToAndroid() maps CUTYPE=UNKNOWN and ROLE=X-FANCY`() {
        testICalendarToAndroid(
            Attendee("mailto:attendee@example.com")
                .add<Attendee>(CuType.UNKNOWN)
                .add(RoleFancy)
        ) {
            getAsInteger(Attendees.ATTENDEE_TYPE) shouldBe Attendees.TYPE_REQUIRED
            getAsInteger(Attendees.ATTENDEE_RELATIONSHIP) shouldBe Attendees.RELATIONSHIP_NONE
        }
    }


    @Test
    fun `iCalendarToAndroid() maps CUTYPE=GROUP and no ROLE`() {
        testICalendarToAndroid(
            Attendee("mailto:attendee@example.com")
                .add(CuType.GROUP)
        ) {
            getAsInteger(Attendees.ATTENDEE_TYPE) shouldBe Attendees.TYPE_REQUIRED
            getAsInteger(Attendees.ATTENDEE_RELATIONSHIP) shouldBe Attendees.RELATIONSHIP_PERFORMER
        }
    }

    @Test
    fun `iCalendarToAndroid() maps CUTYPE=GROUP and ROLE=CHAIR`() {
        testICalendarToAndroid(
            Attendee("mailto:attendee@example.com")
                .add<Attendee>(CuType.GROUP)
                .add(Role.CHAIR)
        ) {
            getAsInteger(Attendees.ATTENDEE_TYPE) shouldBe Attendees.TYPE_REQUIRED
            getAsInteger(Attendees.ATTENDEE_RELATIONSHIP) shouldBe Attendees.RELATIONSHIP_SPEAKER
        }
    }

    @Test
    fun `iCalendarToAndroid() maps CUTYPE=GROUP and ROLE=REQ-PARTICIPANT`() {
        testICalendarToAndroid(
            Attendee("mailto:attendee@example.com")
                .add<Attendee>(CuType.GROUP)
                .add(Role.REQ_PARTICIPANT)
        ) {
            getAsInteger(Attendees.ATTENDEE_TYPE) shouldBe Attendees.TYPE_REQUIRED
            getAsInteger(Attendees.ATTENDEE_RELATIONSHIP) shouldBe Attendees.RELATIONSHIP_PERFORMER
        }
    }

    @Test
    fun `iCalendarToAndroid() maps CUTYPE=GROUP and ROLE=OPT-PARTICIPANT`() {
        testICalendarToAndroid(
            Attendee("mailto:attendee@example.com")
                .add<Attendee>(CuType.GROUP)
                .add(Role.OPT_PARTICIPANT)
        ) {
            getAsInteger(Attendees.ATTENDEE_TYPE) shouldBe Attendees.TYPE_OPTIONAL
            getAsInteger(Attendees.ATTENDEE_RELATIONSHIP) shouldBe Attendees.RELATIONSHIP_PERFORMER
        }
    }

    @Test
    fun `iCalendarToAndroid() maps CUTYPE=GROUP and ROLE=NON-PARTICIPANT`() {
        testICalendarToAndroid(
            Attendee("mailto:attendee@example.com")
                .add<Attendee>(CuType.GROUP)
                .add(Role.NON_PARTICIPANT)
        ) {
            getAsInteger(Attendees.ATTENDEE_TYPE) shouldBe Attendees.TYPE_NONE
            getAsInteger(Attendees.ATTENDEE_RELATIONSHIP) shouldBe Attendees.RELATIONSHIP_PERFORMER
        }
    }

    @Test
    fun `iCalendarToAndroid() maps CUTYPE=GROUP and ROLE=X-FANCY`() {
        testICalendarToAndroid(
            Attendee("mailto:attendee@example.com")
                .add<Attendee>(CuType.GROUP)
                .add(RoleFancy)
        ) {
            getAsInteger(Attendees.ATTENDEE_TYPE) shouldBe Attendees.TYPE_REQUIRED
            getAsInteger(Attendees.ATTENDEE_RELATIONSHIP) shouldBe Attendees.RELATIONSHIP_PERFORMER
        }
    }


    @Test
    fun `iCalendarToAndroid() maps CUTYPE=RESOURCE and no ROLE`() {
        testICalendarToAndroid(
            Attendee("mailto:attendee@example.com")
                .add(CuType.RESOURCE)
        ) {
            getAsInteger(Attendees.ATTENDEE_TYPE) shouldBe Attendees.TYPE_RESOURCE
            getAsInteger(Attendees.ATTENDEE_RELATIONSHIP) shouldBe Attendees.RELATIONSHIP_NONE
        }
    }

    @Test
    fun `iCalendarToAndroid() maps CUTYPE=RESOURCE and ROLE=CHAIR`() {
        testICalendarToAndroid(
            Attendee("mailto:attendee@example.com")
                .add<Attendee>(CuType.RESOURCE)
                .add(Role.CHAIR)
        ) {
            getAsInteger(Attendees.ATTENDEE_TYPE) shouldBe Attendees.TYPE_RESOURCE
            getAsInteger(Attendees.ATTENDEE_RELATIONSHIP) shouldBe Attendees.RELATIONSHIP_SPEAKER
        }
    }

    @Test
    fun `iCalendarToAndroid() maps CUTYPE=RESOURCE and ROLE=REQ-PARTICIPANT`() {
        testICalendarToAndroid(
            Attendee("mailto:attendee@example.com")
                .add<Attendee>(CuType.RESOURCE)
                .add(Role.REQ_PARTICIPANT)
        ) {
            getAsInteger(Attendees.ATTENDEE_TYPE) shouldBe Attendees.TYPE_RESOURCE
            getAsInteger(Attendees.ATTENDEE_RELATIONSHIP) shouldBe Attendees.RELATIONSHIP_NONE
        }
    }

    @Test
    fun `iCalendarToAndroid() maps CUTYPE=RESOURCE and ROLE=OPT-PARTICIPANT`() {
        testICalendarToAndroid(
            Attendee("mailto:attendee@example.com")
                .add<Attendee>(CuType.RESOURCE)
                .add(Role.OPT_PARTICIPANT)
        ) {
            getAsInteger(Attendees.ATTENDEE_TYPE) shouldBe Attendees.TYPE_RESOURCE
            getAsInteger(Attendees.ATTENDEE_RELATIONSHIP) shouldBe Attendees.RELATIONSHIP_NONE
        }
    }

    @Test
    fun `iCalendarToAndroid() maps CUTYPE=RESOURCE and ROLE=NON-PARTICIPANT`() {
        testICalendarToAndroid(
            Attendee("mailto:attendee@example.com")
                .add<Attendee>(CuType.RESOURCE)
                .add(Role.NON_PARTICIPANT)
        ) {
            getAsInteger(Attendees.ATTENDEE_TYPE) shouldBe Attendees.TYPE_RESOURCE
            getAsInteger(Attendees.ATTENDEE_RELATIONSHIP) shouldBe Attendees.RELATIONSHIP_NONE
        }
    }

    @Test
    fun `iCalendarToAndroid() maps CUTYPE=RESOURCE and ROLE=X-FANCY`() {
        testICalendarToAndroid(
            Attendee("mailto:attendee@example.com")
                .add<Attendee>(CuType.RESOURCE)
                .add(RoleFancy)
        ) {
            getAsInteger(Attendees.ATTENDEE_TYPE) shouldBe Attendees.TYPE_RESOURCE
            getAsInteger(Attendees.ATTENDEE_RELATIONSHIP) shouldBe Attendees.RELATIONSHIP_NONE
        }
    }


    @Test
    fun `iCalendarToAndroid() maps CUTYPE=ROOM and no ROLE`() {
        testICalendarToAndroid(
            Attendee("mailto:attendee@example.com")
                .add(CuType.ROOM)
        ) {
            getAsInteger(Attendees.ATTENDEE_TYPE) shouldBe Attendees.TYPE_RESOURCE
            getAsInteger(Attendees.ATTENDEE_RELATIONSHIP) shouldBe Attendees.RELATIONSHIP_PERFORMER
        }
    }

    @Test
    fun `iCalendarToAndroid() maps CUTYPE=ROOM and ROLE=CHAIR`() {
        testICalendarToAndroid(
            Attendee("mailto:attendee@example.com")
                .add<Attendee>(CuType.ROOM)
                .add(Role.CHAIR)
        ) {
            getAsInteger(Attendees.ATTENDEE_TYPE) shouldBe Attendees.TYPE_RESOURCE
            getAsInteger(Attendees.ATTENDEE_RELATIONSHIP) shouldBe Attendees.RELATIONSHIP_PERFORMER
        }
    }

    @Test
    fun `iCalendarToAndroid() maps CUTYPE=ROOM and ROLE=REQ-PARTICIPANT`() {
        testICalendarToAndroid(
            Attendee("mailto:attendee@example.com")
                .add<Attendee>(CuType.ROOM)
                .add(Role.REQ_PARTICIPANT)
        ) {
            getAsInteger(Attendees.ATTENDEE_TYPE) shouldBe Attendees.TYPE_RESOURCE
            getAsInteger(Attendees.ATTENDEE_RELATIONSHIP) shouldBe Attendees.RELATIONSHIP_PERFORMER
        }
    }

    @Test
    fun `iCalendarToAndroid() maps CUTYPE=ROOM and ROLE=OPT-PARTICIPANT`() {
        testICalendarToAndroid(
            Attendee("mailto:attendee@example.com")
                .add<Attendee>(CuType.ROOM)
                .add(Role.OPT_PARTICIPANT)
        ) {
            getAsInteger(Attendees.ATTENDEE_TYPE) shouldBe Attendees.TYPE_RESOURCE
            getAsInteger(Attendees.ATTENDEE_RELATIONSHIP) shouldBe Attendees.RELATIONSHIP_PERFORMER
        }
    }

    @Test
    fun `iCalendarToAndroid() maps CUTYPE=ROOM and ROLE=NON-PARTICIPANT`() {
        testICalendarToAndroid(
            Attendee("mailto:attendee@example.com")
                .add<Attendee>(CuType.ROOM)
                .add(Role.NON_PARTICIPANT)
        ) {
            getAsInteger(Attendees.ATTENDEE_TYPE) shouldBe Attendees.TYPE_RESOURCE
            getAsInteger(Attendees.ATTENDEE_RELATIONSHIP) shouldBe Attendees.RELATIONSHIP_PERFORMER
        }
    }

    @Test
    fun `iCalendarToAndroid() maps CUTYPE=ROOM and ROLE=X-FANCY`() {
        testICalendarToAndroid(
            Attendee("mailto:attendee@example.com")
                .add<Attendee>(CuType.ROOM)
                .add(RoleFancy)
        ) {
            getAsInteger(Attendees.ATTENDEE_TYPE) shouldBe Attendees.TYPE_RESOURCE
            getAsInteger(Attendees.ATTENDEE_RELATIONSHIP) shouldBe Attendees.RELATIONSHIP_PERFORMER
        }
    }


    @Test
    fun `iCalendarToAndroid() maps CUTYPE=X-FANCY and no ROLE`() {
        testICalendarToAndroid(
            Attendee("mailto:attendee@example.com")
                .add(CuTypeFancy)
        ) {
            getAsInteger(Attendees.ATTENDEE_TYPE) shouldBe Attendees.TYPE_REQUIRED
            getAsInteger(Attendees.ATTENDEE_RELATIONSHIP) shouldBe Attendees.RELATIONSHIP_ATTENDEE
        }
    }

    @Test
    fun `iCalendarToAndroid() maps CUTYPE=X-FANCY and ROLE=CHAIR`() {
        testICalendarToAndroid(
            Attendee("mailto:attendee@example.com")
                .add<Attendee>(CuTypeFancy)
                .add(Role.CHAIR)
        ) {
            getAsInteger(Attendees.ATTENDEE_TYPE) shouldBe Attendees.TYPE_REQUIRED
            getAsInteger(Attendees.ATTENDEE_RELATIONSHIP) shouldBe Attendees.RELATIONSHIP_SPEAKER
        }
    }

    @Test
    fun `iCalendarToAndroid() maps CUTYPE=X-FANCY and ROLE=REQ-PARTICIPANT`() {
        testICalendarToAndroid(
            Attendee("mailto:attendee@example.com")
                .add<Attendee>(CuTypeFancy)
                .add<Attendee>(Role.REQ_PARTICIPANT)
        ) {
            getAsInteger(Attendees.ATTENDEE_TYPE) shouldBe Attendees.TYPE_REQUIRED
            getAsInteger(Attendees.ATTENDEE_RELATIONSHIP) shouldBe Attendees.RELATIONSHIP_ATTENDEE
        }
    }

    @Test
    fun `iCalendarToAndroid() maps CUTYPE=X-FANCY and ROLE=OPT-PARTICIPANT`() {
        testICalendarToAndroid(
            Attendee("mailto:attendee@example.com")
                .add<Attendee>(CuTypeFancy)
                .add(Role.OPT_PARTICIPANT)
        ) {
            getAsInteger(Attendees.ATTENDEE_TYPE) shouldBe Attendees.TYPE_OPTIONAL
            getAsInteger(Attendees.ATTENDEE_RELATIONSHIP) shouldBe Attendees.RELATIONSHIP_ATTENDEE
        }
    }

    @Test
    fun `iCalendarToAndroid() maps CUTYPE=X-FANCY and ROLE=NON-PARTICIPANT`() {
        testICalendarToAndroid(
            Attendee("mailto:attendee@example.com")
                .add<Attendee>(CuTypeFancy)
                .add(Role.NON_PARTICIPANT)
        ) {
            getAsInteger(Attendees.ATTENDEE_TYPE) shouldBe Attendees.TYPE_NONE
            getAsInteger(Attendees.ATTENDEE_RELATIONSHIP) shouldBe Attendees.RELATIONSHIP_ATTENDEE
        }
    }

    @Test
    fun `iCalendarToAndroid() maps CUTYPE=X-FANCY and ROLE=X-FANCY`() {
        testICalendarToAndroid(
            Attendee("mailto:attendee@example.com")
                .add<Attendee>(CuTypeFancy)
                .add(RoleFancy)
        ) {
            getAsInteger(Attendees.ATTENDEE_TYPE) shouldBe Attendees.TYPE_REQUIRED
            getAsInteger(Attendees.ATTENDEE_RELATIONSHIP) shouldBe Attendees.RELATIONSHIP_ATTENDEE
        }
    }


    @Test
    fun `iCalendarToAndroid() maps organizer to RELATIONSHIP_ORGANIZER`() {
        testICalendarToAndroid(Attendee("mailto:$DEFAULT_ORGANIZER")) {
            getAsInteger(Attendees.ATTENDEE_RELATIONSHIP) shouldBe Attendees.RELATIONSHIP_ORGANIZER
        }
    }



    // helpers

    private fun testICalendarToAndroid(attendee: Attendee, organizer: String = DEFAULT_ORGANIZER, test: (ContentValues).() -> Unit) {
        val values = ContentValues()
        AttendeeMappings.iCalendarToAndroid(attendee, values, organizer)
        test(values)
    }

    private fun testAndroidToICalendar(values: ContentValues, test: (Attendee).() -> Unit) {
        val attendee = Attendee()
        AttendeeMappings.androidToICalendar(values, attendee)
        test(attendee)
    }

}

private val Attendee.cuType: CuType?
    get() = getParameter<CuType>(Parameter.CUTYPE).getOrNull()

private val Attendee.role: Role?
    get() = getParameter<Role>(Parameter.ROLE).getOrNull()
