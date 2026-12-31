package de.felixlf.gradingscale2.entities.features.weightedgradecalculator.dialog

import de.felixlf.gradingscale2.entities.models.Grade
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.rubric.QuickPercent
import de.felixlf.gradingscale2.entities.settings.CalculationSettings
import de.felixlf.gradingscale2.entities.settings.CalculationStrategies
import de.felixlf.gradingscale2.entities.settings.ShownDecimals
import kotlinx.collections.immutable.persistentListOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class WeightedGradeDialogUIStateTest {

    // Test data
    private val testGradeScaleName = "Test Grade Scale"
    private val testGradeScaleId = "test-scale-id"
    private val testGrades = persistentListOf(
        Grade(namedGrade = "A", percentage = 0.9, idOfGradeScale = testGradeScaleId, nameOfScale = testGradeScaleName, uuid = "UUID-A"),
        Grade(namedGrade = "B", percentage = 0.8, idOfGradeScale = testGradeScaleId, nameOfScale = testGradeScaleName, uuid = "UUID-B"),
        Grade(namedGrade = "C", percentage = 0.7, idOfGradeScale = testGradeScaleId, nameOfScale = testGradeScaleName, uuid = "UUID-C"),
        Grade(namedGrade = "D", percentage = 0.6, idOfGradeScale = testGradeScaleId, nameOfScale = testGradeScaleName, uuid = "UUID-D"),
        Grade(namedGrade = "F", percentage = 0.5, idOfGradeScale = testGradeScaleId, nameOfScale = testGradeScaleName, uuid = "UUID-F"),
    )
    private val testGradeScale = GradeScale(
        id = testGradeScaleId,
        gradeScaleName = testGradeScaleName,
        grades = testGrades,
        totalPoints = 10.0,
    )

    @Test
    fun initialStateWithNullValues() {
        // Arrange
        val uiState = WeightedGradeDialogUIState(
            gradeScale = null,
            percentage = null,
            weight = null,
        )

        // Assert
        assertTrue(uiState.grades.isEmpty())
        assertEquals("", uiState.gradeNameString)
        assertEquals("", uiState.percentageString)
        assertEquals("", uiState.weightString)
        assertEquals("", uiState.relativeWeightString)
    }

    @Test
    fun initialStateWithGradeScaleOnly() {
        // Arrange
        val uiState = WeightedGradeDialogUIState(
            gradeScale = testGradeScale,
            percentage = null,
            weight = null,
        )

        // Assert
        assertEquals(testGrades, uiState.grades)
        assertEquals("", uiState.gradeNameString)
        assertEquals("", uiState.percentageString)
        assertEquals("", uiState.weightString)
        assertEquals("", uiState.relativeWeightString)
    }

    @Test
    fun initialStateWithPercentageOnly() {
        // Arrange
        val uiState = WeightedGradeDialogUIState(
            gradeScale = null,
            percentage = 0.85,
            weight = null,
        )

        // Assert
        assertTrue(uiState.grades.isEmpty())
        assertEquals("", uiState.gradeNameString) // No grade scale to determine grade name
        assertEquals("85", uiState.percentageString) // 85% formatted
        assertEquals("", uiState.weightString)
        assertEquals("", uiState.relativeWeightString) // Need both percentage and weight
    }

    @Test
    fun initialStateWithWeightOnly() {
        // Arrange
        val uiState = WeightedGradeDialogUIState(
            gradeScale = null,
            percentage = null,
            weight = 2.5,
        )

        // Assert
        assertTrue(uiState.grades.isEmpty())
        assertEquals("", uiState.gradeNameString)
        assertEquals("", uiState.percentageString)
        assertEquals("2.5", uiState.weightString)
        assertEquals("", uiState.relativeWeightString) // Need both percentage and weight
    }

    @Test
    fun initialStateWithAllValues() {
        // Arrange
        val uiState = WeightedGradeDialogUIState(
            gradeScale = testGradeScale,
            percentage = 0.85,
            weight = 2.5,
        )

        // Assert
        assertEquals(testGrades, uiState.grades)
        assertEquals("B", uiState.gradeNameString) // 85% is a B in our test scale
        assertEquals("85", uiState.percentageString) // 85%
        assertEquals("2.5", uiState.weightString)
        assertEquals("2.13", uiState.relativeWeightString) // 0.85 * 2.5 = 2.125, rounded to 2.13
    }

    @Test
    fun percentageAtGradeBoundaryValues() {
        // Test each grade boundary
        assertGradeNameForPercentage(0.9, "A")
        assertGradeNameForPercentage(0.85, "B") // Between A and B, should be B
        assertGradeNameForPercentage(0.8, "B")
        assertGradeNameForPercentage(0.75, "C") // Between B and C, should be C
        assertGradeNameForPercentage(0.7, "C")
        assertGradeNameForPercentage(0.65, "D") // Between C and D, should be D
        assertGradeNameForPercentage(0.6, "D")
        assertGradeNameForPercentage(0.55, "F") // Between D and F, should be F
        assertGradeNameForPercentage(0.5, "F")
        assertGradeNameForPercentage(0.45, "F") // Below F, should still be F
    }

    @Test
    fun percentageFormattingTests() {
        // Test different percentage values
        assertPercentageFormat(0.0, "0")
        assertPercentageFormat(0.5, "50")
        assertPercentageFormat(0.75, "75")
        assertPercentageFormat(0.999, "99.9")
        assertPercentageFormat(1.0, "100")
    }

    @Test
    fun weightFormattingTests() {
        // Test different weight values
        assertWeightFormat(0.0, "0")
        assertWeightFormat(1.0, "1")
        assertWeightFormat(1.5, "1.5")
        assertWeightFormat(2.0, "2")
        assertWeightFormat(2.25, "2.25")
        assertWeightFormat(10.0, "10")
    }

    @Test
    fun relativeWeightCalculationTests() {
        // Test relative weight calculations
        assertRelativeWeight(0.8, 2.0, "1.6") // 80% of 2.0
        assertRelativeWeight(0.9, 3.0, "2.7") // 90% of 3.0
        assertRelativeWeight(0.75, 4.0, "3") // 75% of 4.0
        assertRelativeWeight(0.5, 5.0, "2.5") // 50% of 5.0
    }

    @Test
    fun roundingTests() {
        // Test rounding behavior
        assertPercentageFormat(0.333, "33.3") // Should round to 1 decimal place
        assertWeightFormat(1.666, "1.67") // Should round to 2 decimal places
        assertRelativeWeight(0.333, 1.0, "0.33") // Should round properly
    }

    @Test
    fun edgeCaseTests() {
        // Test values at or beyond the expected ranges
        assertPercentageFormat(0.0, "0")
        assertPercentageFormat(1.0, "100")

        // Values outside 0-1 range should be handled appropriately
        val state = WeightedGradeDialogUIState(
            gradeScale = testGradeScale,
            percentage = 1.5, // Above 1.0
            weight = 2.0,
        )
        assertEquals("A", state.gradeNameString) // Should use the highest grade (coerced to 1.0)
        assertEquals("150", state.percentageString) // Shows actual value

        // Negative weights
        val negativeWeightState = WeightedGradeDialogUIState(
            gradeScale = testGradeScale,
            percentage = 0.8,
            weight = -1.0,
        )
        assertEquals("-1", negativeWeightState.weightString)
        assertEquals("-0.8", negativeWeightState.relativeWeightString)
    }

    @Test
    fun `the percentage field is rounded, but never up to the next threshold`() {
        fun textOf(percentage: Double) = WeightedGradeDialogUIState(testGradeScale, percentage, weight = null).percentageString

        assertEquals("66.67", textOf(2.0 / 3.0))
        assertEquals("81", textOf(8.1 / 10.0))
        assertEquals("79.99", textOf(0.79999))
        assertPercentageFormat(0.79999, "80")
    }

    @Test
    fun `percentage and points follow the decimals and the total does not`() {
        fun textsOf(percentage: Double, decimals: ShownDecimals) = with(stateOf(percentage, decimals, weight = 27.5)) {
            listOf(percentageString, relativeWeightString, weightString)
        }

        assertEquals(listOf("57", "16", "27.5"), textsOf(17.0 / 30.0, ShownDecimals.Whole))
        assertEquals(listOf("56.7", "15.6", "27.5"), textsOf(17.0 / 30.0, ShownDecimals.One))
        assertEquals(listOf("56.67", "15.58", "27.5"), textsOf(17.0 / 30.0, ShownDecimals.Two))
        // 79.6 is no B yet, and 21.89 of 27.5 points is neither.
        assertEquals(listOf("79", "21", "27.5"), textsOf(0.796, ShownDecimals.Whole))
        assertEquals(listOf("100", "27.5", "27.5"), textsOf(1.0, ShownDecimals.Whole))
    }

    @Test
    fun `the numbers behind the texts are exact`() {
        val state = stateOf(17.0 / 30.0, ShownDecimals.Whole, weight = 27.5)

        assertEquals(17.0 / 30.0 * 100, state.percentage100)
        assertEquals(17.0 / 30.0 * 27.5, state.points)
        assertNull(WeightedGradeDialogUIState(testGradeScale, percentage = null, weight = 1.0).points)
        assertNull(WeightedGradeDialogUIState(testGradeScale, percentage = 1.0, weight = null).points)
        assertNull(WeightedGradeDialogUIState(testGradeScale, percentage = null, weight = 1.0).percentage100)
    }

    @Test
    fun `a quick button writes what the fields show afterwards`() {
        val state = stateOf(0.75, ShownDecimals.Whole, weight = 2.5)

        assertEquals("100" to "2.5", state.after(QuickPercent.Full).let { it.percentageString to it.relativeWeightString })
        assertEquals("0" to "0", state.after(QuickPercent.Zero).let { it.percentageString to it.relativeWeightString })
    }

    @Test
    fun `the points field never reaches a threshold the grade has not`() {
        val state = WeightedGradeDialogUIState(gradeScale = testGradeScale, percentage = 0.69999, weight = 100.0)

        assertEquals("69.99", state.relativeWeightString)
    }

    @Test
    fun `the quick button of the percentage is selected`() {
        fun quickPercentOf(percentage: Double?) = WeightedGradeDialogUIState(testGradeScale, percentage, weight = 1.0).quickPercent

        assertEquals(QuickPercent.Full, quickPercentOf(1.0))
        assertEquals(QuickPercent.Zero, quickPercentOf(0.0))
        assertNull(quickPercentOf(0.85))
        assertNull(quickPercentOf(null))
    }

    @Test
    fun `the range belongs to the grade of the percentage`() {
        assertEquals(WeightedGradeRange("A", "90", "100"), rangeOf(1.0))
        assertEquals(WeightedGradeRange("B", "80", "89.99"), rangeOf(0.85))
        assertEquals(WeightedGradeRange("F", "0", "59.99"), rangeOf(0.2))
    }

    @Test
    fun `a range of one number says it once`() {
        val scale = testGradeScale.copy(
            grades = testGrades.adding(Grade(namedGrade = "A+", percentage = 1.0, nameOfScale = testGradeScaleName, uuid = "UUID-A+")),
        )

        assertEquals(WeightedGradeRange("A+", "100", null), rangeOf(1.0, scale))
        assertEquals(WeightedGradeRange("A", "90", "99.99"), rangeOf(0.95, scale))
    }

    @Test
    fun `the end of the range follows the decimals and the start does not`() {
        val scale = testGradeScale.copy(
            grades = persistentListOf(testGrades[2], testGrades[0], testGrades[1].copy(percentage = 0.805)),
        )
        fun rangeWith(decimals: ShownDecimals) = stateOf(0.85, decimals, scale = scale).gradeRange

        assertEquals(WeightedGradeRange("B", "80.5", "89"), rangeWith(ShownDecimals.Whole))
        assertEquals(WeightedGradeRange("B", "80.5", "89.9"), rangeWith(ShownDecimals.One))
        assertEquals(WeightedGradeRange("B", "80.5", "89.99"), rangeWith(ShownDecimals.Two))
    }

    @Test
    fun `a grade narrower than the decimals still reads from low to high`() {
        val scale = testGradeScale.copy(
            grades = persistentListOf(testGrades[4], testGrades[0].copy(percentage = 0.92), testGrades[1].copy(percentage = 0.91995)),
        )

        assertEquals(WeightedGradeRange("B", "91.995", "91.999"), rangeOf(0.91997, scale))
        assertEquals(WeightedGradeRange("F", "0", "91.99"), rangeOf(0.6, scale))
    }

    @Test
    fun `a range that is one number in the chosen decimals says it once`() {
        val scale = testGradeScale.copy(grades = persistentListOf(testGrades[1].copy(percentage = 0.89), testGrades[0], testGrades[4]))

        assertEquals(WeightedGradeRange("B", "89", null), stateOf(0.895, ShownDecimals.Whole, scale = scale).gradeRange)
        assertEquals(WeightedGradeRange("B", "89", "89.9"), stateOf(0.895, ShownDecimals.One, scale = scale).gradeRange)
    }

    @Test
    fun `without a scale, a grade or a percentage there is no range`() {
        assertNull(rangeOf(0.85, scale = null))
        assertNull(rangeOf(0.85, testGradeScale.copy(grades = persistentListOf())))
        assertNull(rangeOf(null))
    }

    // Helper methods for testing
    private fun stateOf(
        percentage: Double,
        decimals: ShownDecimals,
        weight: Double = 1.0,
        scale: GradeScale = testGradeScale,
    ) = WeightedGradeDialogUIState(
        gradeScale = scale,
        percentage = percentage,
        weight = weight,
        rounding = CalculationStrategies.resultRounding(CalculationSettings(decimals = decimals)),
    )

    private fun rangeOf(percentage: Double?, scale: GradeScale? = testGradeScale) =
        WeightedGradeDialogUIState(gradeScale = scale, percentage = percentage, weight = 1.0).gradeRange

    private fun assertGradeNameForPercentage(percentage: Double, expectedGradeName: String) {
        val uiState = WeightedGradeDialogUIState(
            gradeScale = testGradeScale,
            percentage = percentage,
            weight = null,
        )
        assertEquals(
            expectedGradeName,
            uiState.gradeNameString,
            "Expected grade name for $percentage to be $expectedGradeName, but was ${uiState.gradeNameString}",
        )
    }

    private fun assertPercentageFormat(percentage: Double, expectedString: String) {
        val uiState = WeightedGradeDialogUIState(
            gradeScale = null,
            percentage = percentage,
            weight = null,
        )
        assertEquals(
            expectedString,
            uiState.percentageString,
            "Expected percentage format for $percentage to be $expectedString, but was ${uiState.percentageString}",
        )
    }

    private fun assertWeightFormat(weight: Double, expectedString: String) {
        val uiState = WeightedGradeDialogUIState(
            gradeScale = null,
            percentage = null,
            weight = weight,
        )
        assertEquals(
            expectedString,
            uiState.weightString,
            "Expected weight format for $weight to be $expectedString, but was ${uiState.weightString}",
        )
    }

    private fun assertRelativeWeight(percentage: Double, weight: Double, expectedString: String) {
        val uiState = WeightedGradeDialogUIState(
            gradeScale = null,
            percentage = percentage,
            weight = weight,
        )
        assertEquals(
            expectedString,
            uiState.relativeWeightString,
            "Expected relative weight for $percentage × $weight to be $expectedString, but was ${uiState.relativeWeightString}",
        )
    }
}
