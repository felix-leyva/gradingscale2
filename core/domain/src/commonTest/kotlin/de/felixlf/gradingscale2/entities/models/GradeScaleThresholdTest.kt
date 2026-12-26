package de.felixlf.gradingscale2.entities.models

import de.felixlf.gradingscale2.entities.rubric.ShippedScaleFixtures.grundschule
import kotlin.test.Test
import kotlin.test.assertEquals

/** Computed percentages land just under a threshold in binary floating point (#146). */
class GradeScaleThresholdTest {

    @Test
    fun `a threshold reached through a division counts`() {
        assertEquals("2", grundschule.nameByPercentageOrNull(8.1 / 10.0))
        assertEquals("5", grundschule.nameByPercentageOrNull(2.3 / 10.0))
        assertEquals("1", grundschule.nameByPercentageOrNull(9.2 / 10.0))
    }

    @Test
    fun `a threshold reached through an average counts`() {
        val average = (0.67 + 0.67 + 0.67) / 3.0

        assertEquals("3", grundschule.nameByPercentageOrNull(average))
    }

    @Test
    fun `a value really below a threshold keeps the lower grade`() {
        assertEquals("3", grundschule.nameByPercentageOrNull(0.81 - 1e-6))
        assertEquals("3", grundschule.copy(totalPoints = 10.0).gradeByPointsOrNull(8.09)?.namedGrade)
        assertEquals("6", grundschule.nameByPercentageOrNull(0.0))
    }
}
