/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.icalendar.validation

import io.kotest.matchers.shouldBe
import org.junit.Test
import java.time.Duration

class FixInvalidDayOffsetPreprocessorTest {
    
    private val processor = FixInvalidDayOffsetPreprocessor()

    /**
     * Calls `processor.fixString` and asserts the result is equal to [expected].
     *
     * @param expected      The expected result
     * @param testValue     The value to test
     * @param parseDuration If `true`, [Duration.parse] is called on the fixed value to make sure it's a valid duration
     */
    private fun assertFixedEquals(expected: String, testValue: String, parseDuration: Boolean = true) {
        // Fix the duration string
        val fixed = processor.repairLine(testValue)

        // Test the duration can now be parsed
        if (parseDuration)
            for (line in fixed.split('\n')) {
                val duration = line.substring(line.indexOf(':') + 1)
                Duration.parse(duration)
            }

        // Assert
        fixed shouldBe expected
    }

    @Test
    fun `repairLine() without occurrence returns line unchanged`() {
        processor.repairLine("Some String") shouldBe "Some String"
    }

    @Test
    fun `repairLine() fixes DURATION value on allowed properties`() {
        // By RFC 5545 the only properties allowed to hold DURATION as a VALUE are:
        // DURATION, REFRESH, RELATED, TRIGGER
        assertFixedEquals("DURATION;VALUE=DURATION:P1D", "DURATION;VALUE=DURATION:PT1D")
        assertFixedEquals("REFRESH-INTERVAL;VALUE=DURATION:P1D", "REFRESH-INTERVAL;VALUE=DURATION:PT1D")
        assertFixedEquals("RELATED-TO;VALUE=DURATION:P1D", "RELATED-TO;VALUE=DURATION:PT1D")
        assertFixedEquals("TRIGGER;VALUE=DURATION:P1D", "TRIGGER;VALUE=DURATION:PT1D")
    }

    @Test
    fun `repairLine() does not fix DURATION value on FREEBUSY`() {
        // The update from RFC 2445 to RFC 5545 disallows using DURATION as a VALUE in FREEBUSY
        assertFixedEquals("FREEBUSY;VALUE=DURATION:PT1D", "FREEBUSY;VALUE=DURATION:PT1D", parseDuration = false)
    }

    @Test
    fun `repairLine() does not fix property not at start of line`() {
        assertFixedEquals("xxDURATION;VALUE=DURATION:PT1D", "xxDURATION;VALUE=DURATION:PT1D", parseDuration = false)
    }

    @Test
    fun `repairLine() fixes invalid day offset`() {
        assertFixedEquals("DURATION:-P1D", "DURATION:-PT1D")
        assertFixedEquals("TRIGGER:-P2D", "TRIGGER:-PT2D")

        assertFixedEquals("DURATION:-P1D", "DURATION:-P1DT")
        assertFixedEquals("TRIGGER:-P2D", "TRIGGER:-P2DT")
    }

    @Test
    fun `repairLine() keeps valid day offset`() {
        assertFixedEquals("DURATION:-PT12H", "DURATION:-PT12H")
        assertFixedEquals("TRIGGER:-PT12H", "TRIGGER:-PT12H")
    }

    @Test
    fun `repairLine() fixes multiple invalid day offsets`() {
        assertFixedEquals("DURATION:-P1D\nTRIGGER:-P2D", "DURATION:-PT1D\nTRIGGER:-PT2D")
        assertFixedEquals("DURATION:-P1D\nTRIGGER:-P2D", "DURATION:-P1DT\nTRIGGER:-P2DT")
    }

    @Test
    fun `repairLine() keeps multiple valid day offsets`() {
        assertFixedEquals("DURATION:-PT12H\nTRIGGER:-PT12H", "DURATION:-PT12H\nTRIGGER:-PT12H")
    }

    @Test
    fun `repairLine() fixes only invalid ones of mixed day offsets`() {
        assertFixedEquals("DURATION:-P1D\nDURATION:-PT12H\nTRIGGER:-P2D", "DURATION:-PT1D\nDURATION:-PT12H\nTRIGGER:-PT2D")
        assertFixedEquals("DURATION:-P1D\nDURATION:-PT12H\nTRIGGER:-P2D", "DURATION:-P1DT\nDURATION:-PT12H\nTRIGGER:-P2DT")
    }

    @Test
    fun `regexpForProblem matches invalid day offset`() {
        val regex = processor.regexpForProblem
        regex.matches("DURATION:PT2D") shouldBe true
        regex.matches("TRIGGER:PT1D") shouldBe true
    }

    @Test
    fun `regexpForProblem does not match valid day offset`() {
        val regex = processor.regexpForProblem
        regex.matches("DURATION:-PT12H") shouldBe false
        regex.matches("TRIGGER:-PT15M") shouldBe false
    }

}