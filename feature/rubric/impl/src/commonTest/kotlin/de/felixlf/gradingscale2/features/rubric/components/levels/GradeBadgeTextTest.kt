package de.felixlf.gradingscale2.features.rubric.components.levels

import kotlin.test.Test
import kotlin.test.assertEquals

class GradeBadgeTextTest {

    @Test
    fun badgeText_leadingToken() {
        assertEquals("15", gradeBadgeText("15 (1+)"))
        assertEquals("10", gradeBadgeText("10 - IV (Sobresaliente)"))
        assertEquals("E1+", gradeBadgeText("E1+"))
        assertEquals("1,0", gradeBadgeText("1,0"))
        assertEquals("A+", gradeBadgeText("A+"))
        assertEquals("1", gradeBadgeText("1"))
        assertEquals("15", gradeBadgeText("  15 (1+) "))
        assertEquals("", gradeBadgeText(""))
        assertEquals("", gradeBadgeText("   "))
    }
}
