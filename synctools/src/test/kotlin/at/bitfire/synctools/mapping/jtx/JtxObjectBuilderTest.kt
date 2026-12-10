/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.mapping.jtx

import android.content.Entity
import android.net.Uri
import at.bitfire.synctools.icalendar.AssociatedComponents
import at.bitfire.synctools.icalendar.ICalendarParser
import at.bitfire.synctools.icalendar.plusAssign
import at.techbee.jtx.JtxContract
import io.kotest.assertions.assertSoftly
import io.kotest.assertions.throwables.shouldThrowWithMessage
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldBeSingle
import io.kotest.matchers.collections.shouldExist
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import net.fortuna.ical4j.model.Component
import net.fortuna.ical4j.model.component.CalendarComponent
import net.fortuna.ical4j.model.component.VJournal
import net.fortuna.ical4j.model.component.VToDo
import net.fortuna.ical4j.model.property.Priority
import net.fortuna.ical4j.model.property.RecurrenceId
import net.fortuna.ical4j.model.property.XProperty
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.StringReader
import java.time.Instant

@RunWith(RobolectricTestRunner::class)
class JtxObjectBuilderTest {

    private val builder = JtxObjectBuilder(
        collectionId = 1,
        fileName = null,
        eTag = null,
        scheduleTag = null,
        flags = 0
    )

    @Test
    fun `build() with VToDo`() {
        val component = AssociatedComponents<CalendarComponent>(
            main = VToDo(),
            exceptions = emptyList()
        )

        val result = builder.build(component)

        assertSoftly(result) {
            main.shouldNotBeNull()
            exceptions.shouldBeEmpty()
            main.entity.entityValues.get(JtxContract.JtxICalObject.COMPONENT) shouldBe "VTODO"
        }
    }

    @Test
    fun `build() with VToDo and exception`() {
        val exception = VToDo().apply {
            this += RecurrenceId(Instant.now())
        }
        val component = AssociatedComponents<CalendarComponent>(
            main = VToDo(),
            exceptions = listOf(exception)
        )

        val result = builder.build(component)

        assertSoftly(result) {
            main.shouldNotBeNull()
            main.entity.entityValues.get(JtxContract.JtxICalObject.COMPONENT) shouldBe "VTODO"
            exceptions.shouldBeSingle().entity.entityValues.get(JtxContract.JtxICalObject.COMPONENT) shouldBe "VTODO"
        }
    }

    @Test
    fun `build() maps PRIORITY to PRIORITY`() {
        val main = VToDo().apply {
            this += Priority(5)
        }
        val component = AssociatedComponents<CalendarComponent>(
            main = main,
            exceptions = emptyList()
        )

        val result = builder.build(component)

        result.main.entity.entityValues.get(JtxContract.JtxICalObject.PRIORITY) shouldBe 5
    }

    @Test
    fun `build() maps X-STATUS to EXTENDED_STATUS`() {
        val main = VToDo().apply {
            this += XProperty(JtxProperty.X_XSTATUS, "Bla")
        }
        val component = AssociatedComponents<CalendarComponent>(
            main = main,
            exceptions = emptyList()
        )

        val result = builder.build(component)

        result.main.entity.entityValues.getAsString(JtxContract.JtxICalObject.EXTENDED_STATUS) shouldBe "Bla"
    }

    @Test
    fun `build() wires implemented builders`() {
        val calendar = ICalendarParser().parse(
            StringReader(
                """
            BEGIN:VCALENDAR
            VERSION:2.0
            PRODID:-//bitfire//test//EN
            BEGIN:VTODO
            UID:rich-uid
            SUMMARY:Rich task
            DESCRIPTION:Description
            CLASS:PRIVATE
            PRIORITY:4
            STATUS:IN-PROCESS
            X-STATUS:custom-status
            PERCENT-COMPLETE:40
            COMPLETED:20260610T120000Z
            X-COMPLETEDTIMEZONE:UTC
            CREATED:20260609T120000Z
            LAST-MODIFIED:20260609T130000Z
            DTSTAMP:20260609T140000Z
            SEQUENCE:3
            COLOR:#FF112233
            CONTACT:Jane Contact
            GEO:37.386013;-122.082932
            X-GEOFENCE-RADIUS:25
            LOCATION;ALTREP="https://domain.example/location":Conference Room
            URL:https://domain.example/task
            DTSTART:20260610T090000Z
            DUE:20260610T100000Z
            RRULE:FREQ=DAILY;COUNT=2
            ATTENDEE;CN=Jane Attendee:mailto:attendee@domain.example
            CATEGORIES:one,two
            COMMENT:comment
            ORGANIZER;CN=Jane Organizer:mailto:organizer@domain.example
            RELATED-TO:parent-uid
            RESOURCES:projector
            BEGIN:VALARM
            ACTION:DISPLAY
            DESCRIPTION:reminder
            TRIGGER:-PT15M
            END:VALARM
            ATTACH;FMTTYPE=text/plain;FILENAME=file.txt:https://domain.example/file.txt
            X-UNKNOWN:unknown
            END:VTODO
            END:VCALENDAR
            """.trimIndent()
            )
        )
        val task = calendar.getComponent<VToDo>(Component.VTODO).get()
        val builder = JtxObjectBuilder(
            collectionId = 23,
            fileName = "rich.ics",
            eTag = "etag",
            scheduleTag = "schedule-tag",
            flags = 7
        )
        val component = AssociatedComponents<CalendarComponent>(
            main = task,
            exceptions = emptyList()
        )

        val result = builder.build(component)

        assertSoftly(result.main.entity.entityValues) {
            getAsLong(JtxContract.JtxICalObject.ICALOBJECT_COLLECTIONID) shouldBe 23L
            getAsString(JtxContract.JtxICalObject.FILENAME) shouldBe "rich.ics"
            getAsString(JtxContract.JtxICalObject.ETAG) shouldBe "etag"
            getAsString(JtxContract.JtxICalObject.SCHEDULETAG) shouldBe "schedule-tag"
            getAsInteger(JtxContract.JtxICalObject.FLAGS) shouldBe 7
            getAsBoolean(JtxContract.JtxICalObject.DIRTY) shouldBe false
            getAsBoolean(JtxContract.JtxICalObject.DELETED) shouldBe false
            getAsString(JtxContract.JtxICalObject.UID) shouldBe "rich-uid"
            getAsString(JtxContract.JtxICalObject.SUMMARY) shouldBe "Rich task"
            getAsString(JtxContract.JtxICalObject.CLASSIFICATION) shouldBe "PRIVATE"
            getAsString(JtxContract.JtxICalObject.STATUS) shouldBe "IN-PROCESS"
            getAsString(JtxContract.JtxICalObject.LOCATION) shouldBe "Conference Room"
            getAsString(JtxContract.JtxICalObject.URL) shouldBe "https://domain.example/task"
            getAsInteger(JtxContract.JtxICalObject.PERCENT) shouldBe 40
            getAsLong(JtxContract.JtxICalObject.SEQUENCE) shouldBe 3L
            getAsInteger(JtxContract.JtxICalObject.COLOR) shouldBe 0xFF112233.toInt()
            getAsString(JtxContract.JtxICalObject.CONTACT) shouldBe "Jane Contact"
            getAsInteger(JtxContract.JtxICalObject.GEOFENCE_RADIUS) shouldBe 25
            get(JtxContract.JtxICalObject.COMPLETED).shouldNotBeNull()
            get(JtxContract.JtxICalObject.CREATED).shouldNotBeNull()
            get(JtxContract.JtxICalObject.LAST_MODIFIED).shouldNotBeNull()
            get(JtxContract.JtxICalObject.DTSTAMP).shouldNotBeNull()
            get(JtxContract.JtxICalObject.DTSTART).shouldNotBeNull()
            get(JtxContract.JtxICalObject.DUE).shouldNotBeNull()
            getAsString(JtxContract.JtxICalObject.RRULE) shouldBe "FREQ=DAILY;COUNT=2"
        }

        val subValues = result.main.entity.subValues
        assertSubValue(
            subValues,
            JtxContract.JtxAttendee.CONTENT_URI,
            JtxContract.JtxAttendee.CALADDRESS,
            "mailto:attendee@domain.example"
        )
        assertSubValue(subValues, JtxContract.JtxCategory.CONTENT_URI, JtxContract.JtxCategory.TEXT, "one")
        assertSubValue(subValues, JtxContract.JtxComment.CONTENT_URI, JtxContract.JtxComment.TEXT, "comment")
        assertSubValue(
            subValues,
            JtxContract.JtxOrganizer.CONTENT_URI,
            JtxContract.JtxOrganizer.CALADDRESS,
            "mailto:organizer@domain.example"
        )
        assertSubValue(subValues, JtxContract.JtxRelatedto.CONTENT_URI, JtxContract.JtxRelatedto.TEXT, "parent-uid")
        assertSubValue(subValues, JtxContract.JtxResource.CONTENT_URI, JtxContract.JtxResource.TEXT, "projector")
        assertSubValue(subValues, JtxContract.JtxAlarm.CONTENT_URI, JtxContract.JtxAlarm.DESCRIPTION, "reminder")
        subValues shouldExist {
            it.uri == JtxContract.JtxUnknown.CONTENT_URI &&
                    it.values.getAsString(JtxContract.JtxUnknown.UNKNOWN_VALUE).contains("X-UNKNOWN")
        }

        assertSoftly(result.main.binaryDataRows.shouldBeSingle()) {
            uri shouldBe JtxContract.JtxAttachment.CONTENT_URI
            values.getAsString(JtxContract.JtxAttachment.URI) shouldBe "https://domain.example/file.txt"
        }
    }

    @Test
    fun `build() with VJournal`() {
        val component = AssociatedComponents<CalendarComponent>(
            main = VJournal(),
            exceptions = emptyList()
        )

        val result = builder.build(component)

        assertSoftly(result) {
            main.shouldNotBeNull()
            exceptions.shouldBeEmpty()
            main.entity.entityValues.get(JtxContract.JtxICalObject.COMPONENT) shouldBe "VJOURNAL"
        }
    }

    @Test
    fun `build() with VJournal and exception`() {
        val exception = VJournal().apply {
            this += RecurrenceId(Instant.now())
        }
        val component = AssociatedComponents<CalendarComponent>(
            main = VJournal(),
            exceptions = listOf(exception)
        )

        val result = builder.build(component)

        assertSoftly(result) {
            main.shouldNotBeNull()
            main.entity.entityValues.get(JtxContract.JtxICalObject.COMPONENT) shouldBe "VJOURNAL"
            exceptions.shouldBeSingle().entity.entityValues.get(JtxContract.JtxICalObject.COMPONENT) shouldBe "VJOURNAL"
        }
    }

    @Test
    fun `build() with VJournal and VToDo exception should throw`() {
        val exception = VToDo().apply {
            this += RecurrenceId(Instant.now())
        }
        val component = AssociatedComponents<CalendarComponent>(
            main = VJournal(),
            exceptions = listOf(exception)
        )

        shouldThrowWithMessage<IllegalArgumentException>("Exceptions need to be of same type as main component") {
            builder.build(component)
        }
    }

    @Test
    fun `build() with VToDo exception and without main component`() {
        val exception = VToDo().apply {
            this += RecurrenceId(Instant.now())
        }
        val component = AssociatedComponents<CalendarComponent>(
            main = null,
            exceptions = listOf(exception)
        )

        val result = builder.build(component)

        assertSoftly(result) {
            main.shouldNotBeNull()
            main.entity.entityValues.get(JtxContract.JtxICalObject.COMPONENT) shouldBe "VTODO"
            exceptions.shouldBeSingle().entity.entityValues.get(JtxContract.JtxICalObject.COMPONENT) shouldBe "VTODO"
        }
    }

    @Test
    fun `build() with VJournal exception and without main component`() {
        val exception = VJournal().apply {
            this += RecurrenceId(Instant.now())
        }
        val component = AssociatedComponents<CalendarComponent>(
            main = null,
            exceptions = listOf(exception)
        )

        val result = builder.build(component)

        assertSoftly(result) {
            main.shouldNotBeNull()
            main.entity.entityValues.get(JtxContract.JtxICalObject.COMPONENT) shouldBe "VJOURNAL"
            exceptions.shouldBeSingle().entity.entityValues.get(JtxContract.JtxICalObject.COMPONENT) shouldBe "VJOURNAL"
        }
    }

    private fun assertSubValue(
        subValues: List<Entity.NamedContentValues>,
        uri: Uri,
        column: String,
        value: String
    ) {
        subValues shouldExist { it.uri == uri && it.values.getAsString(column) == value }
    }
}
