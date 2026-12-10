/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.icalendar

import at.bitfire.dateValue
import io.kotest.assertions.throwables.shouldThrowWithMessage
import net.fortuna.ical4j.model.component.VEvent
import net.fortuna.ical4j.model.property.RecurrenceId
import net.fortuna.ical4j.model.property.Uid
import org.junit.Test

class AssociatedComponentsTest {

    @Test
    fun testEmpty() {
        shouldThrowWithMessage<IllegalArgumentException>("At least one component is required") {
            AssociatedEvents(null, emptyList())
        }
    }

    @Test
    fun testOnlyExceptions_UidNull() {
        AssociatedEvents(null, listOf(
            VEvent(propertyListOf(
                RecurrenceId(dateValue("20250629"))
            ))
        ))
    }

    @Test
    fun testOnlyExceptions_UidNotNull() {
        AssociatedEvents(null, listOf(
            VEvent(propertyListOf(
                Uid("test1"),
                RecurrenceId(dateValue("20250629"))
            ))
        ))
    }

    @Test
    fun testOnlyExceptions_UidNotIdentical() {
        shouldThrowWithMessage<IllegalArgumentException>("Exceptions must not have different UIDs") {
            AssociatedEvents(null, listOf(
                VEvent(propertyListOf(
                    RecurrenceId(dateValue("20250629"))
                )),
                VEvent(propertyListOf(
                    Uid("test1"),
                    RecurrenceId(dateValue("20250630"))
                ))
            ))
        }
    }

    @Test
    fun testOnlyMain_NoUid() {
        AssociatedEvents(VEvent(), emptyList())
    }

    @Test
    fun testOnlyMain_RecurId() {
        shouldThrowWithMessage<IllegalArgumentException>("Main event must not have a RECURRENCE-ID") {
            AssociatedEvents(VEvent(propertyListOf(
                RecurrenceId(dateValue("20250629"))
            )), emptyList())
        }
    }

    @Test
    fun testOnlyMain_Uid() {
        AssociatedEvents(VEvent(propertyListOf(Uid("test1"))), emptyList())
    }

    @Test
    fun testOnlyMain_UidAndRecurId() {
        shouldThrowWithMessage<IllegalArgumentException>("Main event must not have a RECURRENCE-ID") {
            AssociatedEvents(VEvent(propertyListOf(
                Uid("test1"),
                RecurrenceId(dateValue("20250629"))
            )), emptyList())
        }
    }

}