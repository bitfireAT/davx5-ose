/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.icalendar

import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.maps.shouldBeEmpty
import io.kotest.matchers.shouldBe
import net.fortuna.ical4j.model.Calendar
import net.fortuna.ical4j.model.Component
import net.fortuna.ical4j.model.ComponentList
import net.fortuna.ical4j.model.component.VEvent
import net.fortuna.ical4j.model.property.RecurrenceId
import net.fortuna.ical4j.model.property.Sequence
import net.fortuna.ical4j.model.property.Uid
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

class CalendarUidSplitterTest {

    @Test
    fun `associateByUid() with empty calendar returns empty map`() {
        val calendar = Calendar(ComponentList())
        val result = CalendarUidSplitter<VEvent>().associateByUid(calendar, Component.VEVENT)
        result.shouldBeEmpty()
    }

    @Test
    fun `associateByUid() with only exception without UID`() {
        val exception = VEvent(propertyListOf(
            RecurrenceId<Instant>("20250629T000000Z")
        ))
        val calendar = Calendar(componentListOf(exception))
        val result = CalendarUidSplitter<VEvent>().associateByUid(calendar, Component.VEVENT)
        result shouldBe mapOf(
            null to AssociatedEvents(null, listOf(exception))
        )
    }

    @Test
    fun `associateByUid() with only main event without UID`() {
        val mainEvent = VEvent()
        val calendar = Calendar(componentListOf(mainEvent))
        val result = CalendarUidSplitter<VEvent>().associateByUid(calendar, Component.VEVENT)
        result shouldBe mapOf(
            null to AssociatedEvents(mainEvent, emptyList())
        )
    }

    @Test
    fun `associateByUid() with only main event with UID`() {
        val mainEvent = VEvent(propertyListOf(
            Uid("main")
        ))
        val calendar = Calendar(componentListOf(mainEvent))
        val result = CalendarUidSplitter<VEvent>().associateByUid(calendar, Component.VEVENT)
        result shouldBe mapOf(
            "main" to AssociatedEvents(mainEvent, emptyList())
        )
    }


    @Test
    fun `filterBySequence() with empty list returns empty list`() {
        val result = CalendarUidSplitter<VEvent>().filterBySequence(emptyList())
        result shouldBe emptyList<VEvent>()
    }

    @Test
    fun `filterBySequence() with main event and exceptions with multiple sequences keeps highest sequences`() {
        val mainEvent1a = VEvent(propertyListOf(Sequence(1)))
        val mainEvent1b = VEvent(propertyListOf(Sequence(2)))
        val exception1a = VEvent(propertyListOf(
            RecurrenceId<Instant>("20250629T000000Z"),
            Sequence(1)
        ))
        val exception1b = VEvent(propertyListOf(
            RecurrenceId<Instant>("20250629T000000Z"),
            Sequence(2)
        ))
        val exception1c = VEvent(propertyListOf(
            RecurrenceId<Instant>("20250629T000000Z"),
            Sequence(3)
        ))
        val exception2a = VEvent(propertyListOf(
            RecurrenceId<LocalDate>("20250629")
            // Sequence(0)
        ))
        val exception2b = VEvent(propertyListOf(
            RecurrenceId<LocalDate>("20250629"),
            Sequence(1)
        ))
        val result = CalendarUidSplitter<VEvent>().filterBySequence(
            listOf(mainEvent1a, mainEvent1b, exception1a, exception1c, exception1b, exception2a, exception2b)
        )
        result shouldBe listOf(mainEvent1b, exception1c, exception2b)
    }

    @Test
    fun `filterBySequence() with main event and exceptions with single sequence keeps all`() {
        val mainEvent = VEvent(propertyListOf(Sequence(1)))
        val exception1 = VEvent(propertyListOf(
            RecurrenceId<Instant>("20250629T000000Z"),
            Sequence(1)
        ))
        val exception2 = VEvent(propertyListOf(
            RecurrenceId<LocalDate>("20250629")
            // Sequence(0)
        ))
        val result = CalendarUidSplitter<VEvent>().filterBySequence(
            listOf(mainEvent, exception1, exception2)
        )
        result shouldBe listOf(mainEvent, exception1, exception2)
    }

    @Test
    fun `filterBySequence() with only exception with single sequence keeps it`() {
        val exception = VEvent(propertyListOf(
            RecurrenceId<Instant>("20250629T000000Z")
        ))
        val result = CalendarUidSplitter<VEvent>().filterBySequence(listOf(exception))
        result shouldBe listOf(exception)
    }

    @Test
    fun `filterBySequence() with only exceptions with multiple sequences keeps highest sequences`() {
        val exception1a = VEvent(propertyListOf(
            RecurrenceId<Instant>("20250629T000000Z"),
            Sequence(1)
        ))
        val exception1b = VEvent(propertyListOf(
            RecurrenceId<Instant>("20250629T000000Z"),
            Sequence(2)
        ))
        val exception1c = VEvent(propertyListOf(
            RecurrenceId<Instant>("20250629T000000Z"),
            Sequence(3)
        ))
        val exception2a = VEvent(propertyListOf(
            RecurrenceId<LocalDate>("20250629")
            // Sequence(0)
        ))
        val exception2b = VEvent(propertyListOf(
            RecurrenceId<LocalDate>("20250629"),
            Sequence(1)
        ))
        val result = CalendarUidSplitter<VEvent>().filterBySequence(
            listOf(exception1a, exception1c, exception1b, exception2a, exception2b)
        )
        result shouldBe listOf(exception1c, exception2b)
    }

    @Test
    fun `filterBySequence() with only main event with single sequence keeps it`() {
        val mainEvent = VEvent()
        val result = CalendarUidSplitter<VEvent>().filterBySequence(listOf(mainEvent))
        result shouldBe listOf(mainEvent)
    }

    @Test
    fun `filterBySequence() with only main events with multiple sequences keeps highest sequence`() {
        val mainEvent1a = VEvent(propertyListOf(Sequence(1)))
        val mainEvent1b = VEvent(propertyListOf(Sequence(2)))
        val mainEvent1c = VEvent(propertyListOf(Sequence(2)))
        val result = CalendarUidSplitter<VEvent>().filterBySequence(listOf(mainEvent1a, mainEvent1c, mainEvent1b))
        result shouldBe listOf(mainEvent1c)
    }

}