package de.felixlf.gradingscale2.entities.settings

import de.felixlf.gradingscale2.entities.rubric.ShippedScaleFixtures
import kotlin.test.Test
import kotlin.test.assertEquals

class CalculationStrategiesTest {
    private fun ChosenGradeStrategy.percentageOfTwo() = percentageOrNull(ShippedScaleFixtures.grundschule, "2")

    @Test
    fun `every option has its own rule`() {
        val given = ChosenGradePercentage.entries.associateWith {
            CalculationStrategies.chosenGrade(CalculationSettings(chosenGrade = it)).percentageOfTwo()
        }

        val expected = mapOf(
            ChosenGradePercentage.Lowest to 0.81,
            ChosenGradePercentage.Middle to 0.86,
            ChosenGradePercentage.Highest to 0.9199,
        )
        assertEquals<Map<ChosenGradePercentage, Double?>>(expected, given)
    }

    @Test
    fun `who never chose gets the lowest percentage`() {
        assertEquals(ChosenGradePercentage.Lowest, CalculationSettings().chosenGrade)
        assertEquals(0.81, CalculationStrategies.default.percentageOfTwo())
    }
}
