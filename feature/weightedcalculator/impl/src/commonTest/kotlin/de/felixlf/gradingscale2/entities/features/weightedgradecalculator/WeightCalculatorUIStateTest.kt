package de.felixlf.gradingscale2.entities.features.weightedgradecalculator

import de.felixlf.gradingscale2.entities.models.Grade
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.GradeScaleNameAndId
import de.felixlf.gradingscale2.entities.models.weightedgrade.WeightedGrade
import de.felixlf.gradingscale2.entities.settings.CalculationSettings
import de.felixlf.gradingscale2.entities.settings.CalculationStrategies
import de.felixlf.gradingscale2.entities.settings.ShownDecimals
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class WeightCalculatorUIStateTest {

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
    private val testGradeScaleNameAndId = GradeScaleNameAndId(
        name = testGradeScaleName,
        id = testGradeScaleId,
    )

    @Test
    fun `only a loaded empty list has no grade scales`() {
        fun state(isLoading: Boolean, vararg scales: GradeScaleNameAndId) = WeightCalculatorUIState(
            gradeScaleNameAndIds = persistentListOf(*scales),
            selectedGradeScale = null,
            grades = persistentListOf(),
            selectedGrade = null,
            isLoading = isLoading,
        )

        assertTrue(state(isLoading = false).hasNoGradeScales)
        assertFalse(state(isLoading = false).isLoading)
        assertFalse(state(isLoading = true).hasNoGradeScales)
        assertTrue(state(isLoading = true).isLoading)
        assertFalse(state(isLoading = false, testGradeScaleNameAndId).hasNoGradeScales)
    }

    @Test
    fun `weightedGradeSummary should be null when no grade scale is selected`() {
        // Arrange
        val state = WeightCalculatorUIState(
            gradeScaleNameAndIds = persistentListOf(testGradeScaleNameAndId),
            selectedGradeScale = null,
            grades = persistentListOf(
                WeightedGrade(percentage = 0.85, weight = 2.0, uuid = "UUID1"),
            ),
            selectedGrade = null,
        )

        // Assert
        assertNull(state.weightedGradeSummary)
    }

    @Test
    fun `weightedGradeSummary should be null when grades list is empty`() {
        // Arrange
        val state = WeightCalculatorUIState(
            gradeScaleNameAndIds = persistentListOf(testGradeScaleNameAndId),
            selectedGradeScale = testGradeScale,
            grades = persistentListOf(),
            selectedGrade = null,
        )

        // Assert
        assertNull(state.weightedGradeSummary)
    }

    @Test
    fun `weightedGradeSummary should calculate correct values for a single grade`() {
        // Arrange
        val grade = WeightedGrade(percentage = 0.85, weight = 2.0, uuid = "UUID1")
        val state = WeightCalculatorUIState(
            gradeScaleNameAndIds = persistentListOf(testGradeScaleNameAndId),
            selectedGradeScale = testGradeScale,
            grades = persistentListOf(grade),
            selectedGrade = null,
        )

        // Assert
        assertNotNull(state.weightedGradeSummary)
        with(state.weightedGradeSummary!!) {
            assertEquals("B", totalGradeName) // 85% should be B
            assertEquals("85 %", weightedPercentage)
            assertEquals("1.7", earnedPoints) // 0.85 * 2.0
            assertEquals("2", totalPoints)
        }
    }

    @Test
    fun `weightedGradeSummary should calculate correct values for multiple grades`() {
        // Arrange
        val grades = persistentListOf(
            WeightedGrade(percentage = 0.9, weight = 1.0, uuid = "UUID1"), // 0.9 points
            WeightedGrade(percentage = 0.8, weight = 2.0, uuid = "UUID2"), // 1.6 points
            WeightedGrade(percentage = 0.7, weight = 3.0, uuid = "UUID3"), // 2.1 points
        )
        val state = WeightCalculatorUIState(
            gradeScaleNameAndIds = persistentListOf(testGradeScaleNameAndId),
            selectedGradeScale = testGradeScale,
            grades = grades,
            selectedGrade = null,
        )

        // Total points = 0.9 + 1.6 + 2.1 = 4.6
        // Total weight = 1.0 + 2.0 + 3.0 = 6.0
        // Weighted percentage = 4.6 / 6.0 = 0.766..., shown as 76.67 %
        // 76.7% falls between C (70%) and B (80%), so should be C

        // Assert
        assertNotNull(state.weightedGradeSummary)
        with(state.weightedGradeSummary!!) {
            assertEquals("C", totalGradeName)
            assertEquals("76.67 %", weightedPercentage)
            assertEquals("4.6", earnedPoints)
            assertEquals("6", totalPoints)
        }
    }

    @Test
    fun `weightedGrades should be empty when no grade scale is selected`() {
        // Arrange
        val state = WeightCalculatorUIState(
            gradeScaleNameAndIds = persistentListOf(testGradeScaleNameAndId),
            selectedGradeScale = null,
            grades = persistentListOf(
                WeightedGrade(percentage = 0.85, weight = 2.0, uuid = "UUID1"),
            ),
            selectedGrade = null,
        )

        // Assert
        assertTrue(state.weightedGrades.isEmpty())
    }

    @Test
    fun `weightedGrades should be empty when grades list is empty`() {
        // Arrange
        val state = WeightCalculatorUIState(
            gradeScaleNameAndIds = persistentListOf(testGradeScaleNameAndId),
            selectedGradeScale = testGradeScale,
            grades = persistentListOf(),
            selectedGrade = null,
        )

        // Assert
        assertTrue(state.weightedGrades.isEmpty())
    }

    @Test
    fun `weightedGrades should map grades to named grades correctly`() {
        // Arrange
        val grades = persistentListOf(
            WeightedGrade(percentage = 0.95, weight = 1.0, uuid = "UUID1"),
            WeightedGrade(percentage = 0.85, weight = 2.0, uuid = "UUID2"),
            WeightedGrade(percentage = 0.75, weight = 3.0, uuid = "UUID3"),
            WeightedGrade(percentage = 0.65, weight = 4.0, uuid = "UUID4"),
            WeightedGrade(percentage = 0.55, weight = 5.0, uuid = "UUID5"),
        )
        val state = WeightCalculatorUIState(
            gradeScaleNameAndIds = persistentListOf(testGradeScaleNameAndId),
            selectedGradeScale = testGradeScale,
            grades = grades,
            selectedGrade = null,
        )

        // Assert
        assertEquals(5, state.weightedGrades.size)

        // Check each grade was mapped to the correct named grade
        val expectedNames = listOf("A", "B", "C", "D", "F")
        for (i in grades.indices) {
            val weightedGradeWithName = state.weightedGrades[i]
            assertEquals(grades[i], weightedGradeWithName.grade)
            assertEquals(expectedNames[i], weightedGradeWithName.name)
            assertEquals(grades[i].percentage, weightedGradeWithName.percentage)
            assertEquals(grades[i].percentage * grades[i].weight, weightedGradeWithName.relativeWeight)
        }
    }

    @Test
    fun `weightedGrades should handle edge case percentages correctly`() {
        // Arrange
        val grades = persistentListOf(
            WeightedGrade(percentage = 1.0, weight = 1.0, uuid = "UUID1"), // 100% - should be A
            WeightedGrade(percentage = 0.0, weight = 2.0, uuid = "UUID2"), // 0% - should be F (lowest grade)
        )
        val state = WeightCalculatorUIState(
            gradeScaleNameAndIds = persistentListOf(testGradeScaleNameAndId),
            selectedGradeScale = testGradeScale,
            grades = grades,
            selectedGrade = null,
        )

        // Assert
        assertEquals(2, state.weightedGrades.size)
        assertEquals("A", state.weightedGrades[0].name) // 100% is A
        assertEquals("F", state.weightedGrades[1].name) // 0% defaults to F
    }

    @Test
    fun `an average and its entries exactly on a threshold get that grade`() {
        // Arrange: three times 0.7 averages to 0.6999999999999998, one hair below grade C's 0.7.
        val justBelowByRounding = (0.7 + 0.7 + 0.7) / 3
        val state = WeightCalculatorUIState(
            gradeScaleNameAndIds = persistentListOf(testGradeScaleNameAndId),
            selectedGradeScale = testGradeScale,
            grades = persistentListOf(
                WeightedGrade(percentage = 0.7, weight = 1.0, uuid = "UUID1"),
                WeightedGrade(percentage = 0.7, weight = 1.0, uuid = "UUID2"),
                WeightedGrade(percentage = 0.7, weight = 1.0, uuid = "UUID3"),
            ),
            selectedGrade = null,
        )

        // Assert
        assertEquals("C", state.weightedGradeSummary?.totalGradeName)
        assertEquals(
            "C",
            WeightCalculatorUIState(
                gradeScaleNameAndIds = persistentListOf(testGradeScaleNameAndId),
                selectedGradeScale = testGradeScale,
                grades = persistentListOf(WeightedGrade(percentage = justBelowByRounding, weight = 1.0, uuid = "UUID4")),
                selectedGrade = null,
            ).weightedGrades.single().name,
        )
    }

    @Test
    fun `the shown average never reaches a threshold the grade has not`() {
        // Arrange: 69.999 % is below grade C's 70 %.
        val state = WeightCalculatorUIState(
            gradeScaleNameAndIds = persistentListOf(testGradeScaleNameAndId),
            selectedGradeScale = testGradeScale,
            grades = persistentListOf(WeightedGrade(percentage = 0.69999, weight = 1.0, uuid = "UUID1")),
            selectedGrade = null,
        )

        // Assert
        assertEquals("D", state.weightedGradeSummary?.totalGradeName)
        assertEquals("69.99 %", state.weightedGradeSummary?.weightedPercentage)
    }

    @Test
    fun `entry and total points never reach a threshold their grade has not`() {
        // Arrange: 69.999 of 100 points is below grade C's 70.
        val state = WeightCalculatorUIState(
            gradeScaleNameAndIds = persistentListOf(testGradeScaleNameAndId),
            selectedGradeScale = testGradeScale,
            grades = persistentListOf(WeightedGrade(percentage = 0.69999, weight = 100.0, uuid = "UUID1")),
            selectedGrade = null,
        )

        // Assert
        assertEquals("69.99", state.weightedGrades.single().pointsText)
        assertEquals("69.99", state.weightedGradeSummary?.earnedPoints)
    }

    @Test
    fun `result and entries follow the decimals and weights do not`() {
        fun state(decimals: ShownDecimals) = WeightCalculatorUIState(
            gradeScaleNameAndIds = persistentListOf(testGradeScaleNameAndId),
            selectedGradeScale = testGradeScale,
            grades = persistentListOf(
                WeightedGrade(percentage = 17.0 / 30.0, weight = 27.5, uuid = "UUID1"),
                // Below grade B's 80 %, which whole numbers would show.
                WeightedGrade(percentage = 0.796, weight = 10.0, uuid = "UUID2"),
            ),
            selectedGrade = null,
            rounding = CalculationStrategies.resultRounding(CalculationSettings(decimals = decimals)),
        )

        fun assertTexts(decimals: ShownDecimals, summary: List<String>, entries: List<String>) = with(state(decimals)) {
            val result = assertNotNull(weightedGradeSummary)
            assertEquals(summary, listOf(result.weightedPercentage, result.earnedPoints), "$decimals")
            assertEquals(entries, weightedGrades.flatMap { listOf(it.percentText, it.pointsText) }, "$decimals")
            assertEquals("37.5", result.totalPoints)
            assertEquals("37.5", totalWeightText)
            assertEquals((17.0 / 30.0 * 27.5 + 0.796 * 10.0) / 37.5, result.weightedPercentageDouble)
            assertEquals("D", result.totalGradeName)
            assertEquals(listOf("F", "C"), weightedGrades.map { it.name })
        }

        // 23.5433 of 37.5 points, 62.782 %.
        assertTexts(ShownDecimals.Whole, summary = listOf("63 %", "24"), entries = listOf("57", "16", "79", "7"))
        assertTexts(ShownDecimals.One, summary = listOf("62.8 %", "23.5"), entries = listOf("56.7", "15.6", "79.6", "7.9"))
        assertTexts(ShownDecimals.Two, summary = listOf("62.78 %", "23.54"), entries = listOf("56.67", "15.58", "79.6", "7.96"))
    }

    @Test
    fun `the total weight shows without the last bit of the sum`() {
        // Arrange: added in this order the weights give 1.0000000000000002.
        val state = WeightCalculatorUIState(
            gradeScaleNameAndIds = persistentListOf(testGradeScaleNameAndId),
            selectedGradeScale = testGradeScale,
            grades = listOf(0.4, 0.3, 0.2, 0.1)
                .mapIndexed { index, weight -> WeightedGrade(percentage = 0.7, weight = weight, uuid = "UUID$index") }
                .toPersistentList(),
            selectedGrade = null,
        )

        // Assert: the sum is off, what the teacher reads and the grade are not.
        assertNotEquals(1.0, state.totalWeight)
        assertEquals("1", state.totalWeightText)
        assertEquals("1", state.weightedGradeSummary?.totalPoints)
        assertEquals("C", state.weightedGradeSummary?.totalGradeName)
        assertEquals("70 %", state.weightedGradeSummary?.weightedPercentage)
    }
}
