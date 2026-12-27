package de.felixlf.gradingscale2.utils

import kotlin.test.Test
import kotlin.test.assertEquals

class GradedPercentTextTest {
    @Test
    fun gradedPercentText_cutsTheGradedValue() {
        assertEquals("91", 0.9099999999999999.gradedPercentText())
        assertEquals("92", 0.9199999999999999.gradedPercentText())
        assertEquals("87.7", 0.877.gradedPercentText())
        assertEquals("74.15", 0.7415.gradedPercentText())
        assertEquals("80.99", 0.80999.gradedPercentText())
        assertEquals("81", 0.8099999999999999.gradedPercentText())
    }

    @Test
    fun gradedPercentText_boundsAndTrimmedZeros() {
        assertEquals("100", 1.0.gradedPercentText())
        assertEquals("0", 0.0.gradedPercentText())
        assertEquals("84", 0.84.gradedPercentText())
        assertEquals("78.5", 0.785.gradedPercentText())
        assertEquals("87.5", 0.875.gradedPercentText())
    }

    @Test
    fun gradedPercentText_typedExactValue_readsAsTyped() {
        // "91.99" parses to 0.9198999999999999: a plain cut would show "91.98".
        assertEquals("91.99", 0.9198999999999999.gradedPercentText())
        assertEquals("72.12", 0.7212000000000001.gradedPercentText())
        assertEquals("88", 0.88.gradedPercentText())
    }
}
