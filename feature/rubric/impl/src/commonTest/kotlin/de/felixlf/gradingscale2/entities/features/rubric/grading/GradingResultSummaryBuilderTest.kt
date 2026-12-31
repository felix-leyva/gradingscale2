package de.felixlf.gradingscale2.entities.features.rubric.grading

import de.felixlf.gradingscale2.entities.features.rubric.grading.GradingTestFixtures.ANNA
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradingTestFixtures.JONAS
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradingTestFixtures.LENA
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradingTestFixtures.PAUL
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradingTestFixtures.rubric
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.rubric.RubricCalculator
import de.felixlf.gradingscale2.entities.rubric.RubricResult
import de.felixlf.gradingscale2.entities.settings.CalculationSettings
import de.felixlf.gradingscale2.entities.settings.CalculationStrategies
import de.felixlf.gradingscale2.entities.settings.ShownDecimals
import de.felixlf.gradingscale2.entities.usecases.rubric.EvaluationResults
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toPersistentList
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class GradingResultSummaryBuilderTest {
    private val results = GradingTestFixtures.results()

    private fun summary(
        studentId: String,
        results: EvaluationResults = this.results,
        rubric: Rubric = GradingTestFixtures.rubric,
        decimals: ShownDecimals = ShownDecimals.Two,
    ) = build(rubric, results.resultForStudent(studentId)!!.result, results.gradeScale, decimals)

    private fun build(
        rubric: Rubric,
        result: RubricResult,
        gradeScale: GradeScale = GradingTestFixtures.german,
        decimals: ShownDecimals = ShownDecimals.Two,
    ) = GradingResultSummaryBuilder.build(
        rubric,
        gradeScale,
        result,
        CalculationStrategies.resultRounding(CalculationSettings(decimals = decimals)),
    )

    private fun GradingCalculationRow.texts() = listOf(subtotalGradeName, subtotalPercentText, pointsText)

    @Test
    fun summary_lena_isProvisionalWithPointsForCompleteMainsOnly() {
        val lena = summary(LENA)
        assertFalse(lena.isFinal)
        assertEquals(3, lena.gradedCount)
        assertEquals(6, lena.totalCount)
        assertEquals("91", lena.percentText)
        assertEquals("2", lena.gradeName)
        assertEquals("2", lena.gradeBadgeText)
        assertFalse(lena.showsFullGradeName)
        assertEquals(listOf("vocab", "grammar", "exec"), lena.rows.map { it.criterionId })
        assertEquals(listOf("Vocabulary", "Grammar", "Execution"), lena.rows.map { it.name })
        assertEquals(listOf("30", "40", "30"), lena.rows.map { it.weightText })
        // Vocabulary 0.9199999999999999 is grade 1 only thanks to THRESHOLD_EPSILON.
        assertEquals(listOf("1", "92", "27.6"), lena.rows[0].texts())
        assertEquals(listOf(null, null, null), lena.rows[1].texts())
        assertEquals(1 to 3, lena.rows[1].gradedCount to lena.rows[1].totalCount)
        assertEquals(listOf(null, null, null), lena.rows[2].texts())
        assertEquals(0 to 1, lena.rows[2].gradedCount to lena.rows[2].totalCount)
        assertEquals(listOf(true, false, false), lena.rows.map { it.isComplete })
    }

    @Test
    fun summary_anna_isFinalAndThePointsAddUpToTheResult() {
        val anna = summary(ANNA)
        assertTrue(anna.isFinal)
        assertEquals(6, anna.gradedCount)
        assertEquals("87.7", anna.percentText)
        assertEquals("2", anna.gradeBadgeText)
        assertEquals(listOf("2", "90", "27"), anna.rows[0].texts())
        assertEquals(listOf("3", "79.75", "31.9"), anna.rows[1].texts())
        assertEquals(listOf("1", "96", "28.8"), anna.rows[2].texts())
    }

    @Test
    fun summary_jonas() {
        val jonas = summary(JONAS)
        assertEquals("74.15", jonas.percentText)
        assertEquals("3", jonas.gradeBadgeText)
        assertEquals(listOf("3", "73.5", "22.05"), jonas.rows[0].texts())
        assertEquals(listOf("4", "65.75", "26.3"), jonas.rows[1].texts())
        assertEquals(listOf("2", "86", "25.8"), jonas.rows[2].texts())
    }

    @Test
    fun summary_onlyTheResultFollowsTheChosenDecimals_theCalculationDoesNot() {
        val whole = summary(ANNA, decimals = ShownDecimals.Whole)
        val one = summary(JONAS, decimals = ShownDecimals.One)
        val two = summary(ANNA)

        assertEquals("88", whole.percentText)
        assertEquals("74.2", one.percentText)
        assertEquals("87.7", two.percentText)
        assertEquals(listOf("87.7", "74.15", "87.7"), listOf(whole, one, two).map { it.calculationPercentText })
        assertEquals(two.rows, whole.rows)
        assertEquals("79.75", whole.rows[1].subtotalPercentText)
        assertEquals("31.9", whole.rows[1].pointsText)
        assertEquals(two.copy(percentText = "88"), whole)
    }

    @Test
    fun summary_justBelowAThreshold_neverReadsAsTheNextGrade() {
        val grades = GradingTestFixtures.annaGrades.map { it.copy(exactPercent = 0.80999) }
        val results = GradingTestFixtures.results(grades)

        val whole = summary(ANNA, results, decimals = ShownDecimals.Whole)

        assertEquals("3", whole.gradeName)
        assertEquals("80", whole.percentText)
        assertEquals("80.99", whole.calculationPercentText)
        assertEquals(listOf("80.99", "80.99", "80.99"), whole.rows.map { it.subtotalPercentText })
    }

    @Test
    fun summary_nothingGraded_hasNoNumbers() {
        val paul = summary(PAUL)
        assertFalse(paul.isFinal)
        assertEquals(0, paul.gradedCount)
        assertNull(paul.percentText)
        assertNull(paul.calculationPercentText)
        assertNull(paul.gradeName)
        assertNull(paul.gradeBadgeText)
        assertFalse(paul.showsFullGradeName)
        assertTrue(paul.rows.all { it.pointsText == null && it.subtotalPercentText == null && it.gradedCount == 0 })
    }

    @Test
    fun summary_kmk_badgeIsTheFirstWordOfTheGradeName() {
        val kmkRubric = rubric.copy(gradeScaleId = "kmk")
        val grades = GradingTestFixtures.annaGrades.map { it.copy(levelKey = "kmk-15 (1+)") }
        val kmk = summary(ANNA, GradingTestFixtures.results(grades, kmkRubric, GradingTestFixtures.kmk), kmkRubric)
        assertEquals("15 (1+)", kmk.gradeName)
        assertEquals("15", kmk.gradeBadgeText)
        assertTrue(kmk.showsFullGradeName)
        assertEquals("97.5", kmk.percentText)
    }

    @Test
    fun summary_totalWeight() {
        val anna = summary(ANNA)
        assertEquals("100", anna.totalWeightText)
        assertEquals("87.7", anna.percentText)
        assertTrue(anna.isFinal)
        assertFalse(summary(LENA).isFinal)
        assertEquals("100", summary(LENA).totalWeightText)

        // Rubric requires the main weights to sum to 1, so a "90" total cannot exist: check a float sum below 1 instead
        // (0.3 + 0.6 + 0.1 = 0.9999999999999999 reads "100", half up like every weight) and the empty rubric ("0").
        val weights = listOf(0.3, 0.6, 0.1)
        val uneven = rubric.copy(criteria = rubric.criteria.zip(weights) { main, weight -> main.copy(weight = weight) }.toPersistentList())
        val result = RubricCalculator.calculate(uneven, GradingTestFixtures.german, GradingTestFixtures.annaGrades.toImmutableList())
        assertEquals(0.9999999999999999, weights.sum())
        assertEquals("100", build(uneven, result).totalWeightText)
        val empty = rubric.copy(criteria = persistentListOf(), descriptors = persistentListOf())
        val emptyResult = RubricCalculator.calculate(empty, GradingTestFixtures.german, persistentListOf())
        assertEquals("0", build(empty, emptyResult).totalWeightText)
    }
}
