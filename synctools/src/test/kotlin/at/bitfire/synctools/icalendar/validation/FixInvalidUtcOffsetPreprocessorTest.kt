/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.icalendar.validation

import io.kotest.matchers.shouldBe
import org.junit.Test

class FixInvalidUtcOffsetPreprocessorTest {
    
    private val processor = FixInvalidUtcOffsetPreprocessor()

    @Test
    fun `repairLine() without occurrence returns line unchanged`() {
        processor.repairLine("Some String") shouldBe "Some String"
    }

    @Test
    fun `repairLine() fixes invalid TZOFFSETFROM`() {
        processor.repairLine("TZOFFSETFROM:+5730") shouldBe "TZOFFSETFROM:+005730"
    }

    @Test
    fun `repairLine() keeps valid TZOFFSETFROM`() {
        processor.repairLine("TZOFFSETFROM:+005730") shouldBe "TZOFFSETFROM:+005730"
    }

    @Test
    fun `repairLine() fixes invalid TZOFFSETTO`() {
        processor.repairLine("TZOFFSETTO:+5730") shouldBe "TZOFFSETTO:+005730"
    }

    @Test
    fun `repairLine() keeps valid TZOFFSETTO`() {
        processor.repairLine("TZOFFSETTO:+005730") shouldBe "TZOFFSETTO:+005730"
    }


    @Test
    fun `regexpForProblem matches invalid TZOFFSETTO`() {
        val regex = processor.regexpForProblem
        regex.matches("TZOFFSETTO:+5730") shouldBe true
    }

    @Test
    fun `regexpForProblem does not match valid TZOFFSETTO`() {
        val regex = processor.regexpForProblem
        regex.matches("TZOFFSETTO:+005730") shouldBe false
    }

}