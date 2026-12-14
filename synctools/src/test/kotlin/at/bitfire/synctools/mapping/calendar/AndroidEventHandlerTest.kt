/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.mapping.calendar

import android.content.Entity
import android.provider.CalendarContract.Events
import android.provider.CalendarContract.ExtendedProperties
import androidx.core.content.contentValuesOf
import at.bitfire.dateTimeValue
import at.bitfire.dateValue
import at.bitfire.synctools.icalendar.dtStart
import at.bitfire.synctools.icalendar.recurrenceId
import at.bitfire.synctools.storage.calendar.EventAndExceptions
import at.bitfire.synctools.storage.calendar.EventsContract
import io.kotest.assertions.assertSoftly
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldBeSingle
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.optional.shouldBePresent
import io.kotest.matchers.shouldBe
import net.fortuna.ical4j.model.Parameter
import net.fortuna.ical4j.model.Property
import net.fortuna.ical4j.model.TimeZoneRegistryFactory
import net.fortuna.ical4j.model.parameter.Value
import net.fortuna.ical4j.model.property.DtStart
import net.fortuna.ical4j.model.property.ExDate
import net.fortuna.ical4j.model.property.ProdId
import net.fortuna.ical4j.model.property.RRule
import net.fortuna.ical4j.model.property.RecurrenceId
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.Instant
import java.time.ZonedDateTime
import java.time.temporal.Temporal
import kotlin.jvm.optionals.getOrNull

@RunWith(RobolectricTestRunner::class)
class AndroidEventHandlerTest {

    private val handler = AndroidEventHandler(
        accountName = "account@example.com",
        prodIdGenerator = DefaultProdIdGenerator(javaClass.simpleName)
    )

    private val tzRegistry = TimeZoneRegistryFactory.getInstance().createRegistry()
    private val tzShanghai = tzRegistry.getTimeZone("Asia/Shanghai")!!
    private val tzVienna = tzRegistry.getTimeZone("Europe/Vienna")!!


    // mapToVEvents → MappingResult.associatedEvents

    @Test
    fun `mapToVEvents processes exceptions`() {
        val result = handler.mapToVEvents(
            eventAndExceptions = EventAndExceptions(
                main = Entity(contentValuesOf(
                    Events.TITLE to "Recurring non-all-day event with exception",
                    Events.DTSTART to 1594056600000L,
                    Events.EVENT_TIMEZONE to tzVienna.id,
                    Events.ALL_DAY to 0,
                    Events.RRULE to "FREQ=DAILY;COUNT=10"
                )),
                exceptions = listOf(
                    Entity(contentValuesOf(
                        Events.ORIGINAL_INSTANCE_TIME to 1594143000000L,
                        Events.ORIGINAL_ALL_DAY to 0,
                        Events.DTSTART to 1594038600000L,
                        Events.EVENT_TIMEZONE to tzShanghai.id,
                        Events.ALL_DAY to 0,
                        Events.TITLE to "Event moved to one hour later"
                    ))
                )
            )
        ).associatedEvents

        assertSoftly(result.main.shouldNotBeNull()) {
            summary?.value shouldBe "Recurring non-all-day event with exception"
            dtStart<ZonedDateTime>() shouldBe DtStart(dateTimeValue("20200706T193000", tzVienna))
            getProperty<RRule<Temporal>>(Property.RRULE).getOrNull()?.value shouldBe "FREQ=DAILY;COUNT=10"
        }
        assertSoftly(result.exceptions.shouldBeSingle()) {
            recurrenceId shouldBe RecurrenceId(dateTimeValue("20200707T193000", tzVienna))
            dtStart<ZonedDateTime>() shouldBe DtStart(dateTimeValue("20200706T203000", tzShanghai))
            summary?.value shouldBe "Event moved to one hour later"
        }
    }

    @Test
    fun `mapToVEvents ignores exception when there's only one invalid RRULE`() {
        val result = handler.mapToVEvents(
            eventAndExceptions = EventAndExceptions(
                main = Entity(contentValuesOf(
                    Events.TITLE to "Factically non-recurring non-all-day event with exception",
                    Events.DTSTART to 1594056600000L,
                    Events.EVENT_TIMEZONE to tzVienna.id,
                    Events.ALL_DAY to 0,
                    Events.RRULE to "FREQ=DAILY;UNTIL=20200706T173000Z"
                )),
                exceptions = listOf(
                    Entity(contentValuesOf(
                        Events.ORIGINAL_INSTANCE_TIME to 1594143000000L,
                        Events.ORIGINAL_ALL_DAY to 0,
                        Events.DTSTART to 1594038600000L,
                        Events.EVENT_TIMEZONE to tzShanghai.id,
                        Events.ALL_DAY to 0,
                        Events.TITLE to "Event moved to one hour later"
                    ))
                )
            )
        ).associatedEvents

        assertSoftly(result.main.shouldNotBeNull()) {
            summary?.value shouldBe "Factically non-recurring non-all-day event with exception"
            dtStart<ZonedDateTime>() shouldBe DtStart(dateTimeValue("20200706T193000", tzVienna))
            getProperties<RRule<*>>(Property.RRULE).shouldBeEmpty()
        }
        result.exceptions.shouldBeEmpty()
    }

    @Test
    fun `mapToVEvents rewrites cancelled exception to EXDATE`() {
        val result = handler.mapToVEvents(
            eventAndExceptions = EventAndExceptions(
                main = Entity(contentValuesOf(
                    Events.TITLE to "Recurring all-day event with cancelled exception",
                    Events.DTSTART to 1594056600000L,
                    Events.EVENT_TIMEZONE to tzVienna.id,
                    Events.ALL_DAY to 0,
                    Events.RRULE to "FREQ=DAILY;COUNT=10"
                )),
                exceptions = listOf(
                    Entity(contentValuesOf(
                        Events.ORIGINAL_INSTANCE_TIME to 1594143000000L,
                        Events.ORIGINAL_ALL_DAY to 0,
                        Events.DTSTART to 1594143000000L,
                        Events.ALL_DAY to 0,
                        Events.EVENT_TIMEZONE to tzShanghai.id,
                        Events.STATUS to Events.STATUS_CANCELED
                    ))
                )
            )
        ).associatedEvents

        assertSoftly(result.main.shouldNotBeNull()) {
            summary?.value shouldBe "Recurring all-day event with cancelled exception"
            dtStart<ZonedDateTime>() shouldBe DtStart(dateTimeValue("20200706T193000", tzVienna))
            getProperty<RRule<*>>(Property.RRULE).getOrNull()?.value shouldBe "FREQ=DAILY;COUNT=10"
            getProperty<ExDate<*>>(Property.EXDATE).shouldBePresent().dates.shouldBeSingle() shouldBe
                    dateTimeValue("20200707T193000", tzVienna)
        }
        result.exceptions.shouldBeEmpty()
    }

    @Test
    fun `mapToVEvents rewrites cancelled all-day exception to EXDATE with VALUE=DATE`() {
        val result = handler.mapToVEvents(
            eventAndExceptions = EventAndExceptions(
                main = Entity(contentValuesOf(
                    Events.TITLE to "Recurring all-day event with cancelled all-day exception",
                    Events.DTSTART to 1594056600000L,
                    Events.EVENT_TIMEZONE to "UTC",
                    Events.ALL_DAY to 1,    // main event is all-day
                    Events.RRULE to "FREQ=DAILY;COUNT=10"
                )),
                exceptions = listOf(
                    Entity(contentValuesOf(
                        Events.ORIGINAL_INSTANCE_TIME to 1594143000000L,
                        Events.ORIGINAL_ALL_DAY to 1,    // exception is all-day
                        Events.DTSTART to 1594143000000L,
                        Events.ALL_DAY to 1,
                        Events.EVENT_TIMEZONE to "UTC",
                        Events.STATUS to Events.STATUS_CANCELED
                    ))
                )
            )
        ).associatedEvents

        val main = result.main.shouldNotBeNull()
        assertSoftly(main) {
            summary?.value shouldBe "Recurring all-day event with cancelled all-day exception"
            getProperty<RRule<*>>(Property.RRULE).shouldBePresent().value shouldBe "FREQ=DAILY;COUNT=10"
        }
        assertSoftly(main.getProperty<ExDate<*>>(Property.EXDATE).shouldBePresent()) {
            // EXDATE has VALUE=DATE
            getParameter<Value>(Parameter.VALUE).shouldBePresent() shouldBe Value.DATE
            dates.shouldBeSingle() shouldBe dateValue("20200707")
        }
        result.exceptions.shouldBeEmpty()
    }

    @Test
    fun `mapToVEvents rewrites cancelled exception using UTC to EXDATE`() {
        val result = handler.mapToVEvents(
            eventAndExceptions = EventAndExceptions(
                main = Entity(contentValuesOf(
                    Events.TITLE to "Recurring all-day event with cancelled exception",
                    Events.DTSTART to 1594056600000L,
                    Events.EVENT_TIMEZONE to "UTC",
                    Events.ALL_DAY to 0,
                    Events.RRULE to "FREQ=DAILY;COUNT=10"
                )),
                exceptions = listOf(
                    Entity(contentValuesOf(
                        Events.ORIGINAL_INSTANCE_TIME to 1594143000000L,
                        Events.ORIGINAL_ALL_DAY to 0,
                        Events.DTSTART to 1594143000000L,
                        Events.ALL_DAY to 0,
                        Events.EVENT_TIMEZONE to "UTC",
                        Events.STATUS to Events.STATUS_CANCELED
                    ))
                )
            )
        ).associatedEvents

        assertSoftly(result.main.shouldNotBeNull()) {
            summary?.value shouldBe "Recurring all-day event with cancelled exception"
            dtStart<Instant>() shouldBe DtStart(dateTimeValue("20200706T173000Z"))
            getProperty<RRule<*>>(Property.RRULE).getOrNull()?.value shouldBe "FREQ=DAILY;COUNT=10"
            getRequiredProperty<ExDate<*>>(Property.EXDATE) shouldBe ExDate<Temporal>("20200707T173000Z")
        }
        result.exceptions.shouldBeEmpty()
    }

    @Test
    fun `mapToVEvents ignores cancelled exception without RECURRENCE-ID`() {
        val result = handler.mapToVEvents(
            eventAndExceptions = EventAndExceptions(
                main = Entity(contentValuesOf(
                    Events.TITLE to "Recurring all-day event with cancelled exception and no RECURRENCE-ID",
                    Events.DTSTART to 1594056600000L,
                    Events.EVENT_TIMEZONE to tzVienna.id,
                    Events.ALL_DAY to 0,
                    Events.RRULE to "FREQ=DAILY;COUNT=10"
                )),
                exceptions = listOf(
                    Entity(contentValuesOf(
                        Events.ORIGINAL_ALL_DAY to 0,
                        Events.DTSTART to 1594143000000L,
                        Events.ALL_DAY to 0,
                        Events.EVENT_TIMEZONE to tzShanghai.id,
                        Events.STATUS to Events.STATUS_CANCELED
                    ))
                )
            )
        ).associatedEvents

        assertSoftly(result.main.shouldNotBeNull()) {
            summary?.value shouldBe "Recurring all-day event with cancelled exception and no RECURRENCE-ID"
            dtStart<ZonedDateTime>() shouldBe DtStart(dateTimeValue("20200706T193000", tzVienna))
            getProperty<RRule<*>>(Property.RRULE).getOrNull()?.value shouldBe "FREQ=DAILY;COUNT=10"
            getProperty<ExDate<*>>(Property.EXDATE).getOrNull().shouldBeNull()
        }
        result.exceptions.shouldBeEmpty()
    }


    @Test
    fun `mapToVEvents generates DTSTAMP`() {
        val result = handler.mapToVEvents(
            eventAndExceptions = EventAndExceptions(
                main = Entity(contentValuesOf(
                    Events.DTSTART to 1594056600000L
                )),
                exceptions = emptyList()
            )
        ).associatedEvents

        result.main?.dateTimeStamp?.date.shouldNotBeNull()
    }


    @Test
    fun `mapToVEvents generates PRODID (no packages)`() {
        val result = handler.mapToVEvents(
            eventAndExceptions = EventAndExceptions(
                main = Entity(contentValuesOf(
                    Events.DTSTART to 1594056600000L
                )),
                exceptions = emptyList()
            )
        ).associatedEvents

        result.prodId shouldBe ProdId(javaClass.simpleName)
    }

    @Test
    fun `mapToVEvents generates PRODID (two packages)`() {
        val result = handler.mapToVEvents(
            eventAndExceptions = EventAndExceptions(
                main = Entity(contentValuesOf(
                    Events.DTSTART to 1594056600000L,
                    Events.MUTATORS to "pkg1,pkg2"
                )),
                exceptions = emptyList()
            )
        ).associatedEvents

        result.prodId shouldBe ProdId(javaClass.simpleName)
    }


    // mapToVEvents → MappingResult.uid

    @Test
    fun `mapToVEvents generates UID when necessary`() {
        val result = handler.mapToVEvents(
            eventAndExceptions = EventAndExceptions(
                main = Entity(contentValuesOf(
                    Events.DTSTART to 1594056600000L
                )),
                exceptions = emptyList()
            )
        )

        assertSoftly(result) {
            generatedUid.shouldBeTrue()
            associatedEvents.main?.uid?.getOrNull()?.value shouldBe uid
        }
    }

    @Test
    fun `mapToVEvents takes UID from main event row`() {
        val result = handler.mapToVEvents(
            eventAndExceptions = EventAndExceptions(
                main = Entity(contentValuesOf(
                    Events.DTSTART to 1594056600000L,
                    Events.UID_2445 to "sample-uid"
                )),
                exceptions = emptyList()
            )
        )

        assertSoftly(result) {
            generatedUid.shouldBeFalse()
            uid shouldBe "sample-uid"
            associatedEvents.main?.uid?.getOrNull()?.value shouldBe "sample-uid"
        }
    }

    @Test
    fun `mapToVEvents takes UID from Google Calendar data row`() {
        val result = handler.mapToVEvents(
            eventAndExceptions = EventAndExceptions(
                main = Entity(contentValuesOf(
                    Events.DTSTART to 1594056600000L
                )).apply {
                    addSubValue(ExtendedProperties.CONTENT_URI, contentValuesOf(
                        ExtendedProperties.NAME to EventsContract.EXTNAME_GOOGLE_CALENDAR_UID,
                        ExtendedProperties.VALUE to "sample-uid"
                    ))
                },
                exceptions = emptyList()
            )
        )

        assertSoftly(result) {
            generatedUid.shouldBeFalse()
            uid shouldBe "sample-uid"
            associatedEvents.main?.uid?.getOrNull()?.value shouldBe "sample-uid"
        }
    }

    @Test
    fun `mapToVEvents prefers UID from main event row over Google Calendar data row`() {
        val result = handler.mapToVEvents(
            eventAndExceptions = EventAndExceptions(
                main = Entity(contentValuesOf(
                    Events.DTSTART to 1594056600000L,
                    Events.UID_2445 to "sample-uid"
                )).apply {
                    addSubValue(ExtendedProperties.CONTENT_URI, contentValuesOf(
                        ExtendedProperties.NAME to EventsContract.EXTNAME_GOOGLE_CALENDAR_UID,
                        ExtendedProperties.VALUE to "google-calendar"
                    ))
                },
                exceptions = emptyList()
            )
        )

        assertSoftly(result) {
            generatedUid.shouldBeFalse()
            uid shouldBe "sample-uid"
            associatedEvents.main?.uid?.getOrNull()?.value shouldBe "sample-uid"
        }
    }

}