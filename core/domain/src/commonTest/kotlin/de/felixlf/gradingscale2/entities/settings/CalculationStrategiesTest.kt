package de.felixlf.gradingscale2.entities.settings

import de.felixlf.gradingscale2.entities.rubric.ShippedScaleFixtures
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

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

    @Test
    fun `the highest percentage has the shown decimals`() {
        val given = ShownDecimals.entries.associateWith {
            CalculationStrategies.chosenGrade(CalculationSettings(ChosenGradePercentage.Highest, it)).percentageOfTwo()
        }

        val expected = mapOf(ShownDecimals.Whole to 0.91, ShownDecimals.One to 0.919, ShownDecimals.Two to 0.9199)
        assertEquals<Map<ShownDecimals, Double?>>(expected, given)
    }

    @Test
    fun `every option rounds to its own decimals`() {
        val given = ShownDecimals.entries.associateWith { CalculationStrategies.resultRounding(CalculationSettings(decimals = it)) }

        assertEquals(mapOf(ShownDecimals.Whole to 0, ShownDecimals.One to 1, ShownDecimals.Two to 2), given.mapValues { it.value.decimals })
        assertEquals(
            mapOf(ShownDecimals.Whole to "57", ShownDecimals.One to "56.7", ShownDecimals.Two to "56.67"),
            given.mapValues { it.value.percentText(17.0 / 30, ShippedScaleFixtures.grundschule) },
        )
    }

    @Test
    fun `who never chose and the calculation sheet get two decimals`() {
        assertEquals(ShownDecimals.Two, CalculationSettings().decimals)
        assertEquals("56.67", CalculationStrategies.defaultRounding.percentText(17.0 / 30, null))
        assertEquals("56.67", CalculationStrategies.calculationSheet.percentText(17.0 / 30, null))
    }

    /** The flow of the setting drops what is equal, so that no screen is built again for nothing. */
    @Test
    fun `the same option gives an equal rounding`() {
        val settings = CalculationSettings(ChosenGradePercentage.Middle, ShownDecimals.One)

        assertEquals(
            CalculationStrategies.resultRounding(CalculationSettings(decimals = ShownDecimals.One)),
            CalculationStrategies.resultRounding(settings),
        )
        assertNotEquals(CalculationStrategies.defaultRounding, CalculationStrategies.resultRounding(settings))
    }
}
