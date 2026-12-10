/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.mapping

import at.bitfire.synctools.icalendar.plusAssign
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import net.fortuna.ical4j.model.Parameter
import net.fortuna.ical4j.model.parameter.Rsvp
import net.fortuna.ical4j.model.parameter.XParameter
import net.fortuna.ical4j.model.property.Attendee
import net.fortuna.ical4j.model.property.Uid
import org.json.JSONException
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class UnknownPropertyTest {

    @Test
    fun `fromJsonString() returns property with name and value`() {
        val prop = UnknownProperty.fromJsonString("[ \"UID\", \"PropValue\" ]")

        prop.shouldBeInstanceOf<Uid>()
        prop.name shouldBe "UID"
        prop.value shouldBe "PropValue"
    }

    @Test
    fun `fromJsonString() with parameters returns property with parameters`() {
        val prop = UnknownProperty.fromJsonString("[ \"ATTENDEE\", \"PropValue\", { \"x-param1\": \"value1\", \"x-param2\": \"value2\" } ]")

        prop.shouldBeInstanceOf<Attendee>()
        prop.name shouldBe "ATTENDEE"
        prop.value shouldBe "PropValue"
        prop.parameterList.all shouldHaveSize 2
        prop.getRequiredParameter<Parameter>("x-param1").value shouldBe "value1"
        prop.getRequiredParameter<Parameter>("x-param2").value shouldBe "value2"
    }

    @Test
    fun `fromJsonString() with invalid JSON throws JSONException`() {
        shouldThrow<JSONException> {
            UnknownProperty.fromJsonString("This isn't JSON")
        }
    }


    @Test
    fun `toString() includes added parameters`() {
        val attendee = Attendee("mailto:test@test.at")
        attendee.toString().trim() shouldBe "ATTENDEE:mailto:test@test.at"

        attendee += Rsvp(true)
        attendee += XParameter("X-My-Param", "SomeValue")
        attendee.toString().trim() shouldBe "ATTENDEE;RSVP=TRUE;X-My-Param=SomeValue:mailto:test@test.at"
    }

}
