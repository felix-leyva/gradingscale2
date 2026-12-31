package de.felixlf.gradingscale2.features.rubric.components.share

import kotlin.test.Test
import kotlin.test.assertEquals

class GradeSharePercentFormatTest {

    @Test
    fun formatSharePercent_roundsHalfUp() {
        assertEquals("0", formatSharePercent(0.0))
        assertEquals("18", formatSharePercent(0.18))
        assertEquals("12.5", formatSharePercent(0.125))
        assertEquals("10.9", formatSharePercent(0.1089))
        assertEquals("33.3", formatSharePercent(1.0 / 3.0))
        assertEquals("100", formatSharePercent(0.9996))
        assertEquals("100", formatSharePercent(1.0))
        assertEquals("60", formatSharePercent(0.1 + 0.2 + 0.30000000000000004))
    }
}
