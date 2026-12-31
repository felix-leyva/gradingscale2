package de.felixlf.gradingscale2.entities.features.rubric.grading

import kotlin.test.Test
import kotlin.test.assertEquals

class GradingPercentTextTest {
    @Test
    fun pointsText_roundsHalfUp() {
        assertEquals("27.6", 0.27599999999999997.pointsText())
        assertEquals("22.05", 0.2205.pointsText())
        assertEquals("32.11", 0.32105.pointsText())
        assertEquals("21.01", 0.21009.pointsText())
        assertEquals("27", 0.27.pointsText())
    }
}
