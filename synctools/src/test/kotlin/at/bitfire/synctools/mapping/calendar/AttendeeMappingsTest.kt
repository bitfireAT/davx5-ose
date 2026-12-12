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
    fun testAndroidToICalendar_TypeRequired_RelationshipAttendee() {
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
    fun testAndroidToICalendar_TypeRequired_RelationshipOrganizer() {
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
    fun testAndroidToICalendar_TypeRequired_RelationshipPerformer() {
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
    fun testAndroidToICalendar_TypeRequired_RelationshipSpeaker() {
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
    fun testAndroidToICalendar_TypeRequired_RelationshipNone() {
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
    fun testAndroidToICalendar_TypeOptional_RelationshipAttendee() {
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
    fun testAndroidToICalendar_TypeOptional_RelationshipOrganizer() {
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
    fun testAndroidToICalendar_TypeOptional_RelationshipPerformer() {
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
    fun testAndroidToICalendar_TypeOptional_RelationshipSpeaker() {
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
    fun testAndroidToICalendar_TypeOptional_RelationshipNone() {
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
    fun testAndroidToICalendar_TypeNone_RelationshipAttendee() {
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
    fun testAndroidToICalendar_TypeNone_RelationshipOrganizer() {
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
    fun testAndroidToICalendar_TypeNone_RelationshipPerformer() {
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
    fun testAndroidToICalendar_TypeNone_RelationshipSpeaker() {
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
    fun testAndroidToICalendar_TypeNone_RelationshipNone() {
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
    fun testAndroidToICalendar_TypeResource_RelationshipAttendee() {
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
    fun testAndroidToICalendar_TypeResource_RelationshipOrganizer() {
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
    fun testAndroidToICalendar_TypeResource_RelationshipPerformer() {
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
    fun testAndroidToICalendar_TypeResource_RelationshipSpeaker() {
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
    fun testAndroidToICalendar_TypeResource_RelationshipNone() {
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
    fun testICalendarToAndroid_CuTypeNone_RoleNone() {
        val result = iCalendarToAndroid(Attendee("mailto:attendee@example.com"))

        result shouldBe contentValuesOf(
            Attendees.ATTENDEE_TYPE to Attendees.TYPE_REQUIRED,
            Attendees.ATTENDEE_RELATIONSHIP to Attendees.RELATIONSHIP_ATTENDEE
        )
    }

    @Test
    fun testICalendarToAndroid_CuTypeNone_RoleChair() {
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
    fun testICalendarToAndroid_CuTypeNone_RoleReqParticipant() {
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
    fun testICalendarToAndroid_CuTypeNone_RoleOptParticipant() {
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
    fun testICalendarToAndroid_CuTypeNone_RoleNonParticipant() {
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
    fun testICalendarToAndroid_CuTypeNone_RoleXValue() {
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
    fun testICalendarToAndroid_CuTypeIndividual_RoleNone() {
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
    fun testICalendarToAndroid_CuTypeIndividual_RoleChair() {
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
    fun testICalendarToAndroid_CuTypeIndividual_RoleReqParticipant() {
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
    fun testICalendarToAndroid_CuTypeIndividual_RoleOptParticipant() {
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
    fun testICalendarToAndroid_CuTypeIndividual_RoleNonParticipant() {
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
    fun testICalendarToAndroid_CuTypeIndividual_RoleXValue() {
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
    fun testICalendarToAndroid_CuTypeUnknown_RoleNone() {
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
    fun testICalendarToAndroid_CuTypeUnknown_RoleChair() {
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
    fun testICalendarToAndroid_CuTypeUnknown_RoleReqParticipant() {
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
    fun testICalendarToAndroid_CuTypeUnknown_RoleOptParticipant() {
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
    fun testICalendarToAndroid_CuTypeUnknown_RoleNonParticipant() {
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
    fun testICalendarToAndroid_CuTypeUnknown_RoleXValue() {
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
    fun testICalendarToAndroid_CuTypeGroup_RoleNone() {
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
    fun testICalendarToAndroid_CuTypeGroup_RoleChair() {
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
    fun testICalendarToAndroid_CuTypeGroup_RoleReqParticipant() {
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
    fun testICalendarToAndroid_CuTypeGroup_RoleOptParticipant() {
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
    fun testICalendarToAndroid_CuTypeGroup_RoleNonParticipant() {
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
    fun testICalendarToAndroid_CuTypeGroup_RoleXValue() {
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
    fun testICalendarToAndroid_CuTypeResource_RoleNone() {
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
    fun testICalendarToAndroid_CuTypeResource_RoleChair() {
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
    fun testICalendarToAndroid_CuTypeResource_RoleReqParticipant() {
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
    fun testICalendarToAndroid_CuTypeResource_RoleOptParticipant() {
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
    fun testICalendarToAndroid_CuTypeResource_RoleNonParticipant() {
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
    fun testICalendarToAndroid_CuTypeResource_RoleXValue() {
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
    fun testICalendarToAndroid_CuTypeRoom_RoleNone() {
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
    fun testICalendarToAndroid_CuTypeRoom_RoleChair() {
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
    fun testICalendarToAndroid_CuTypeRoom_RoleReqParticipant() {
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
    fun testICalendarToAndroid_CuTypeRoom_RoleOptParticipant() {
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
    fun testICalendarToAndroid_CuTypeRoom_RoleNonParticipant() {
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
    fun testICalendarToAndroid_CuTypeRoom_RoleXValue() {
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
    fun testICalendarToAndroid_CuTypeXValue_RoleNone() {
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
    fun testICalendarToAndroid_CuTypeXValue_RoleChair() {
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
    fun testICalendarToAndroid_CuTypeXValue_RoleReqParticipant() {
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
    fun testICalendarToAndroid_CuTypeXValue_RoleOptParticipant() {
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
    fun testICalendarToAndroid_CuTypeXValue_RoleNonParticipant() {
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
    fun testICalendarToAndroid_CuTypeXValue_RoleXValue() {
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
    fun testICalendarToAndroid_Organizer() {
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
