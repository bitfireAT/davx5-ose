/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.mapping.calendar.handler

import android.content.ContentValues
import android.content.Entity
import android.provider.CalendarContract.Attendees
import androidx.core.content.contentValuesOf
import io.kotest.assertions.assertSoftly
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldBeSingle
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.optional.shouldBePresent
import io.kotest.matchers.shouldBe
import net.fortuna.ical4j.model.Parameter
import net.fortuna.ical4j.model.Property
import net.fortuna.ical4j.model.component.VEvent
import net.fortuna.ical4j.model.parameter.CuType
import net.fortuna.ical4j.model.parameter.Email
import net.fortuna.ical4j.model.parameter.PartStat
import net.fortuna.ical4j.model.parameter.Role
import net.fortuna.ical4j.model.parameter.Rsvp
import net.fortuna.ical4j.model.property.Attendee
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.net.URI
import kotlin.jvm.optionals.getOrNull

@RunWith(RobolectricTestRunner::class)
class AttendeesHandlerTest {

    private val handler = AttendeesHandler()

    @Test
    fun `Attendee is email address`() {
        val entity = Entity(ContentValues())
        entity.addSubValue(Attendees.CONTENT_URI, contentValuesOf(
            Attendees.ATTENDEE_EMAIL to "attendee@example.com"
        ))
        val result = VEvent()

        handler.process(entity, entity, result)

        result.firstAttendee.calAddress shouldBe URI("mailto:attendee@example.com")
    }

    @Test
    fun `Attendee is other URI`() {
        val entity = Entity(ContentValues())
        entity.addSubValue(Attendees.CONTENT_URI, contentValuesOf(
            Attendees.ATTENDEE_ID_NAMESPACE to "https",
            Attendees.ATTENDEE_IDENTITY to "//example.com/principals/attendee"
        ))
        val result = VEvent()

        handler.process(entity, entity, result)

        result.firstAttendee.calAddress shouldBe URI("https://example.com/principals/attendee")
    }

    @Test
    fun `Attendee is email address with other URI`() {
        val entity = Entity(ContentValues())
        entity.addSubValue(Attendees.CONTENT_URI, contentValuesOf(
            Attendees.ATTENDEE_EMAIL to "attendee@example.com",
            Attendees.ATTENDEE_ID_NAMESPACE to "https",
            Attendees.ATTENDEE_IDENTITY to "//example.com/principals/attendee"
        ))
        val result = VEvent()

        handler.process(entity, entity, result)

        assertSoftly(result.getProperties<Attendee>(Property.ATTENDEE).shouldBeSingle()) {
            calAddress shouldBe URI("https://example.com/principals/attendee")
            getParameter<Email>(Parameter.EMAIL).shouldBePresent().value shouldBe "attendee@example.com"
        }
    }


    @Test
    fun `Attendee with relationship ATTENDEE or ORGANIZER generates empty user-type`() {
        for (relationship in arrayOf(Attendees.RELATIONSHIP_ATTENDEE, Attendees.RELATIONSHIP_ORGANIZER))
            for (type in arrayOf(Attendees.TYPE_REQUIRED, Attendees.TYPE_OPTIONAL, Attendees.TYPE_NONE, null)) {
                val entity = Entity(ContentValues())
                entity.addSubValue(Attendees.CONTENT_URI, contentValuesOf(
                    Attendees.ATTENDEE_EMAIL to "attendee@example.com",
                    Attendees.ATTENDEE_RELATIONSHIP to relationship,
                    Attendees.ATTENDEE_TYPE to type
                ))
                val result = VEvent()

                handler.process(entity, entity, result)

                result.firstAttendee.cuType.shouldBeNull()
            }
    }

    @Test
    fun `Attendee with relationship PERFORMER generates user-type GROUP`() {
        for (type in arrayOf(Attendees.TYPE_REQUIRED, Attendees.TYPE_OPTIONAL, Attendees.TYPE_NONE, null)) {
            val entity = Entity(ContentValues())
            entity.addSubValue(Attendees.CONTENT_URI, contentValuesOf(
                Attendees.ATTENDEE_EMAIL to "attendee@example.com",
                Attendees.ATTENDEE_RELATIONSHIP to Attendees.RELATIONSHIP_PERFORMER,
                Attendees.ATTENDEE_TYPE to type
            ))
            val result = VEvent()

            handler.process(entity, entity, result)

            result.firstAttendee.cuType shouldBe CuType.GROUP
        }
    }

    @Test
    fun `Attendee with relationship SPEAKER generates chair role (user-type person)`() {
        for (type in arrayOf(Attendees.TYPE_REQUIRED, Attendees.TYPE_OPTIONAL, Attendees.TYPE_NONE, null)) {
            val entity = Entity(ContentValues())
            entity.addSubValue(Attendees.CONTENT_URI, contentValuesOf(
                Attendees.ATTENDEE_EMAIL to "attendee@example.com",
                Attendees.ATTENDEE_RELATIONSHIP to Attendees.RELATIONSHIP_SPEAKER,
                Attendees.ATTENDEE_TYPE to type
            ))
            val result = VEvent()

            handler.process(entity, entity, result)

            assertSoftly(result.firstAttendee) {
                cuType.shouldBeNull()
                role shouldBe Role.CHAIR
            }
        }
    }

    @Test
    fun `Attendee with relationship SPEAKER generates chair role (user-type RESOURCE)`() {
        val entity = Entity(ContentValues())
        entity.addSubValue(Attendees.CONTENT_URI, contentValuesOf(
            Attendees.ATTENDEE_EMAIL to "attendee@example.com",
            Attendees.ATTENDEE_RELATIONSHIP to Attendees.RELATIONSHIP_SPEAKER,
            Attendees.ATTENDEE_TYPE to Attendees.TYPE_RESOURCE
        ))
        val result = VEvent()

        handler.process(entity, entity, result)

        assertSoftly(result.firstAttendee) {
            cuType shouldBe CuType.RESOURCE
            role shouldBe Role.CHAIR
        }
    }

    @Test
    fun `Attendee with relationship NONE generates user-type UNKNOWN`() {
        for (relationship in arrayOf(Attendees.RELATIONSHIP_NONE, null))
            for (type in arrayOf(Attendees.TYPE_REQUIRED, Attendees.TYPE_OPTIONAL, Attendees.TYPE_NONE, null)) {
                val entity = Entity(ContentValues())
                entity.addSubValue(Attendees.CONTENT_URI, contentValuesOf(
                    Attendees.ATTENDEE_EMAIL to "attendee@example.com",
                    Attendees.ATTENDEE_RELATIONSHIP to relationship,
                    Attendees.ATTENDEE_TYPE to type
                ))
                val result = VEvent()

                handler.process(entity, entity, result)

                result.firstAttendee.cuType shouldBe CuType.UNKNOWN
            }
    }


    @Test
    fun `Attendee with type NONE doesn't generate ROLE`() {
        for (relationship in arrayOf(Attendees.RELATIONSHIP_ATTENDEE, Attendees.RELATIONSHIP_ORGANIZER, Attendees.RELATIONSHIP_PERFORMER, Attendees.RELATIONSHIP_NONE, null)) {
            val entity = Entity(ContentValues())
            entity.addSubValue(Attendees.CONTENT_URI, contentValuesOf(
                Attendees.ATTENDEE_EMAIL to "attendee@example.com",
                Attendees.ATTENDEE_RELATIONSHIP to relationship,
                Attendees.ATTENDEE_TYPE to Attendees.TYPE_NONE
            ))
            val result = VEvent()

            handler.process(entity, entity, result)

            result.firstAttendee.role.shouldBeNull()
        }
    }

    @Test
    fun `Attendee with type REQUIRED doesn't generate ROLE`() {
        for (relationship in arrayOf(Attendees.RELATIONSHIP_ATTENDEE, Attendees.RELATIONSHIP_ORGANIZER, Attendees.RELATIONSHIP_PERFORMER, Attendees.RELATIONSHIP_NONE, null)) {
            val entity = Entity(ContentValues())
            entity.addSubValue(Attendees.CONTENT_URI, contentValuesOf(
                Attendees.ATTENDEE_EMAIL to "attendee@example.com",
                Attendees.ATTENDEE_RELATIONSHIP to relationship,
                Attendees.ATTENDEE_TYPE to Attendees.TYPE_REQUIRED
            ))
            val result = VEvent()

            handler.process(entity, entity, result)

            result.firstAttendee.role.shouldBeNull()
        }
    }

    @Test
    fun `Attendee with type OPTIONAL generates OPTIONAL role`() {
        for (relationship in arrayOf(Attendees.RELATIONSHIP_ATTENDEE, Attendees.RELATIONSHIP_ORGANIZER, Attendees.RELATIONSHIP_PERFORMER, Attendees.RELATIONSHIP_NONE, null)) {
            val entity = Entity(ContentValues())
            entity.addSubValue(Attendees.CONTENT_URI, contentValuesOf(
                Attendees.ATTENDEE_EMAIL to "attendee@example.com",
                Attendees.ATTENDEE_RELATIONSHIP to relationship,
                Attendees.ATTENDEE_TYPE to Attendees.TYPE_OPTIONAL
            ))
            val result = VEvent()

            handler.process(entity, entity, result)

            result.firstAttendee.role shouldBe Role.OPT_PARTICIPANT
        }
    }

    @Test
    fun `Attendee with type RESOURCE generates user-type RESOURCE`() {
        for (relationship in arrayOf(Attendees.RELATIONSHIP_ATTENDEE, Attendees.RELATIONSHIP_ORGANIZER, Attendees.RELATIONSHIP_NONE, null)) {
            val entity = Entity(ContentValues())
            entity.addSubValue(Attendees.CONTENT_URI, contentValuesOf(
                Attendees.ATTENDEE_EMAIL to "attendee@example.com",
                Attendees.ATTENDEE_RELATIONSHIP to relationship,
                Attendees.ATTENDEE_TYPE to Attendees.TYPE_RESOURCE
            ))
            val result = VEvent()

            handler.process(entity, entity, result)

            result.firstAttendee.cuType shouldBe CuType.RESOURCE
        }
    }

    @Test
    fun `Attendee with type RESOURCE (relationship PERFORMER) generates user-type ROOM`() {
        val entity = Entity(ContentValues())
        entity.addSubValue(Attendees.CONTENT_URI, contentValuesOf(
            Attendees.ATTENDEE_EMAIL to "attendee@example.com",
            Attendees.ATTENDEE_RELATIONSHIP to Attendees.RELATIONSHIP_PERFORMER,
            Attendees.ATTENDEE_TYPE to Attendees.TYPE_RESOURCE
        ))
        val result = VEvent()

        handler.process(entity, entity, result)

        result.firstAttendee.cuType shouldBe CuType.ROOM
    }


    @Test
    fun `Attendee without participation status`() {
        val entity = Entity(ContentValues())
        entity.addSubValue(Attendees.CONTENT_URI, contentValuesOf(
            Attendees.ATTENDEE_EMAIL to "attendee@example.com"
        ))
        val result = VEvent()

        handler.process(entity, entity, result)

        result.firstAttendee.partStat.shouldBeNull()
    }

    @Test
    fun `Attendee with participation status INVITED`() {
        val entity = Entity(ContentValues())
        entity.addSubValue(Attendees.CONTENT_URI, contentValuesOf(
            Attendees.ATTENDEE_EMAIL to "attendee@example.com",
            Attendees.ATTENDEE_STATUS to Attendees.ATTENDEE_STATUS_INVITED
        ))
        val result = VEvent()

        handler.process(entity, entity, result)

        result.firstAttendee.partStat shouldBe PartStat.NEEDS_ACTION
    }

    @Test
    fun `Attendee with participation status ACCEPTED`() {
        val entity = Entity(ContentValues())
        entity.addSubValue(Attendees.CONTENT_URI, contentValuesOf(
            Attendees.ATTENDEE_EMAIL to "attendee@example.com",
            Attendees.ATTENDEE_STATUS to Attendees.ATTENDEE_STATUS_ACCEPTED
        ))
        val result = VEvent()

        handler.process(entity, entity, result)

        result.firstAttendee.partStat shouldBe PartStat.ACCEPTED
    }

    @Test
    fun `Attendee with participation status DECLINED`() {
        val entity = Entity(ContentValues())
        entity.addSubValue(Attendees.CONTENT_URI, contentValuesOf(
            Attendees.ATTENDEE_EMAIL to "attendee@example.com",
            Attendees.ATTENDEE_STATUS to Attendees.ATTENDEE_STATUS_DECLINED
        ))
        val result = VEvent()

        handler.process(entity, entity, result)

        result.firstAttendee.partStat shouldBe PartStat.DECLINED
    }

    @Test
    fun `Attendee with participation status TENTATIVE`() {
        val entity = Entity(ContentValues())
        entity.addSubValue(Attendees.CONTENT_URI, contentValuesOf(
            Attendees.ATTENDEE_EMAIL to "attendee@example.com",
            Attendees.ATTENDEE_STATUS to Attendees.ATTENDEE_STATUS_TENTATIVE
        ))
        val result = VEvent()

        handler.process(entity, entity, result)

        result.firstAttendee.partStat shouldBe PartStat.TENTATIVE
    }

    @Test
    fun `Attendee with participation status NONE`() {
        val entity = Entity(ContentValues())
        entity.addSubValue(Attendees.CONTENT_URI, contentValuesOf(
            Attendees.ATTENDEE_EMAIL to "attendee@example.com",
            Attendees.ATTENDEE_STATUS to Attendees.ATTENDEE_STATUS_NONE
        ))
        val result = VEvent()

        handler.process(entity, entity, result)

        result.firstAttendee.partStat.shouldBeNull()
    }


    @Test
    fun `Attendee RSVP`() {
        val entity = Entity(ContentValues())
        entity.addSubValue(Attendees.CONTENT_URI, contentValuesOf(
            Attendees.ATTENDEE_EMAIL to "attendee@example.com"
        ))
        val result = VEvent()

        handler.process(entity, entity, result)

        result.firstAttendee.getParameter<Rsvp>(Parameter.RSVP).shouldBePresent().rsvp.shouldBeTrue()
    }

}

private val VEvent.firstAttendee: Attendee
    get() = getProperty<Attendee>(Property.ATTENDEE).shouldBePresent()

private val Attendee.cuType: CuType?
    get() = getParameter<CuType>(Parameter.CUTYPE).getOrNull()

private val Attendee.role: Role?
    get() = getParameter<Role>(Parameter.ROLE).getOrNull()

private val Attendee.partStat: PartStat?
    get() = getParameter<PartStat>(Parameter.PARTSTAT).getOrNull()
