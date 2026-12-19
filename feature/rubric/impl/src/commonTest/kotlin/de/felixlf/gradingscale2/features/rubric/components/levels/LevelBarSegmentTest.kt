package de.felixlf.gradingscale2.features.rubric.components.levels

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LevelBarSegmentTest {

    @Test
    fun showsNumber_boundaryAt6() {
        assertFalse(LevelBarSegment(rampIndex = 0, number = 1, widthPercent = 5).showsNumber)
        assertTrue(LevelBarSegment(rampIndex = 0, number = 1, widthPercent = 6).showsNumber)
    }
}
