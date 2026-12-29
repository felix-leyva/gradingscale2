package de.felixlf.gradingscale2.entities.features.rubric.students

import de.felixlf.gradingscale2.entities.features.rubric.students.EvaluationTestFixtures.anna
import de.felixlf.gradingscale2.entities.features.rubric.students.EvaluationTestFixtures.evaluation
import de.felixlf.gradingscale2.entities.features.rubric.students.EvaluationTestFixtures.results
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.models.rubric.CriterionGrade
import de.felixlf.gradingscale2.entities.models.rubric.RosterStudent
import de.felixlf.gradingscale2.entities.models.rubric.Student
import de.felixlf.gradingscale2.entities.rubric.RubricCalculator
import de.felixlf.gradingscale2.entities.rubric.StudentGradingStatus
import de.felixlf.gradingscale2.utils.PercentRounding
import de.felixlf.gradingscale2.utils.fractionToPercentText
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toPersistentList
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class StudentStatusItemsTest {

    @Test
    fun items_keepTheirOrder_evenWithReversedResults() {
        val known = results()
        val reversed = known.copy(studentResults = known.studentResults.reversed().toImmutableList())
        val items = StudentStatusItems.of(evaluation, reversed)

        assertEquals(listOf("s1", "s2", "s3", "s4"), items.map { it.studentId })
        assertEquals(listOf("Anna Becker", "Jonas Weber", "Lena Hoffmann", "Paul Schneider"), items.map { it.name })
        assertIs<StudentGradingStatus.Complete>(items[0].status)
        assertEquals("87.7", items[0].percentText)
        assertEquals("2", items[0].gradeName)
        assertEquals("74.2", items[1].percentText)
        assertEquals("3", items[1].gradeName)
        assertEquals(StudentGradingStatus.InProgress(gradedCount = 1, totalCount = 2), items[2].status)
        assertEquals(StudentGradingStatus.NotStarted, items[3].status)
        assertEquals(listOf(true, true, false, false), items.map { it.isDone })
    }

    @Test
    fun items_membersThenGradedLeavers_openStudentKept_unknownKeepsAll() {
        val evaluation = RosterTestFixtures.evaluation
        val items = StudentStatusItems.of(evaluation, RosterTestFixtures.results())
        assertEquals(RosterTestFixtures.listedIds, items.map { it.studentId })
        assertEquals(listOf(RosterTestFixtures.LENA, RosterTestFixtures.MIA), items.filter { it.hasLeftClass }.map { it.studentId })
        assertIs<StudentGradingStatus.Complete>(items[5].status)
        assertEquals(StudentGradingStatus.InProgress(gradedCount = 1, totalCount = 2), items[6].status)

        val withBen = StudentStatusItems.of(evaluation, RosterTestFixtures.results(), keepStudentId = RosterTestFixtures.BEN)
        assertEquals(RosterTestFixtures.listedIdsWithBen, withBen.map { it.studentId })
        assertEquals(StudentGradingStatus.NotStarted, withBen[5].status)
        assertEquals(RosterTestFixtures.listedIdsWithBen, StudentStatusItems.of(evaluation, results = null).map { it.studentId })
    }

    @Test
    fun items_onlyGradesWithoutTheirLevel_areInProgressWithNothingGraded() {
        val gone = listOf("speaking", "writing").map { CriterionGrade("e1", "s4", it, levelKey = "gone") }

        val items = StudentStatusItems.of(evaluation, results(grades = EvaluationTestFixtures.classGrades + gone))

        assertEquals(StudentGradingStatus.InProgress(gradedCount = 0, totalCount = 2), items[3].status)
        assertNull(items[3].percentText)
        assertFalse(items[3].isDone)
    }

    @Test
    fun items_percentAndGradeOnlyForComplete() {
        val items = StudentStatusItems.of(evaluation, results())
        items.drop(2).forEach { item ->
            assertNull(item.percentText)
            assertNull(item.gradeName)
        }
    }

    @Test
    fun items_unknownResults_haveNoStatus() {
        val items = StudentStatusItems.of(evaluation, results = null)
        assertEquals(4, items.size)
        items.forEach { item ->
            assertNull(item.status)
            assertNull(item.percentText)
            assertFalse(item.isDone)
        }
    }

    @Test
    fun items_studentMissingFromResults_isNotStarted() {
        val newcomer = Student("s9", "Mia Koch")
        val grown = evaluation.copy(students = (evaluation.students + RosterStudent(newcomer)).toPersistentList())
        val items = StudentStatusItems.of(grown, results())
        assertEquals(listOf("s1", "s2", "s3", "s9", "s4"), items.map { it.studentId }, "in A–Z place, not appended")
        assertEquals(StudentGradingStatus.NotStarted, items[3].status)
    }

    @Test
    fun item_blankName_isMarkedMissing() {
        val items = StudentStatusItems.of(
            evaluation.copy(students = evaluation.students.replacingAt(0, RosterStudent(anna.copy(name = " ")))),
            results(),
        )
        assertTrue(items[0].isNameMissing)
        assertFalse(items[1].isNameMissing)
    }

    @Test
    fun item_percentText_cutsToTwoDecimals_trimsZeros_neverRoundsUpToTheNextThreshold() {
        fun percentOf(fraction: Double) = StudentStatusItem("s1", "Anna Becker", StudentGradingStatus.Complete(fraction, null)).percentText
        assertEquals("80.99", percentOf(0.80999))
        assertEquals("80", percentOf(0.8))
        assertEquals("29", percentOf(0.29))
        assertEquals("87.7", percentOf(0.877))
        assertEquals("87.65", percentOf(0.8765))
        assertEquals("80.5", percentOf(0.805))
        assertEquals("99.99", percentOf(0.99999))
        assertEquals("100", percentOf(1.0))
        assertEquals("0", percentOf(0.0))
        assertEquals("0", percentOf(Double.NaN))
        // Within the grade's threshold epsilon of 81 %: graded, and shown, as 81 %.
        assertEquals("81", percentOf(0.80999999999))
        assertEquals("81", percentOf(0.8099999999999999))
        assertEquals("80", percentOf(0.7999999999999999))
    }

    @Test
    fun item_percentText_matchesTheCalculatorsGrade_forFloatSumsOnAThreshold() {
        // 0.25 × 0.27 + 0.75 × 0.99 = 0.8099999999999999 (81 % in real arithmetic); 0.1 + 0.7 + 0.0 = 0.7999999999999999.
        assertTextAndGrade(listOf(0.25 to 0.27, 0.75 to 0.99), rawCut = "80.99", text = "81", grade = "2")
        assertTextAndGrade(listOf(0.1 to 1.0, 0.7 to 1.0, 0.2 to 0.0), rawCut = "79.99", text = "80", grade = "3")
    }

    /** Real RubricCalculator result on the German scale (2 ≥ 81 %, 3 ≥ 67 %) for leaf mains `weight to score`. */
    private fun assertTextAndGrade(mains: List<Pair<Double, Double>>, rawCut: String, text: String, grade: String) {
        val rubric = EvaluationTestFixtures.rubric.copy(
            criteria = mains.mapIndexed { index, (weight, _) -> Criterion("c$index", "Criterion $index", weight) }.toPersistentList(),
        )
        val grades = mains.mapIndexed { index, (_, score) -> EvaluationTestFixtures.grade("s1", "c$index", score) }.toImmutableList()
        val result = RubricCalculator.calculate(rubric, EvaluationTestFixtures.germanScale, grades)
        val status = assertIs<StudentGradingStatus.Complete>(StudentGradingStatus.of(result))
        // Distractor: cutting the raw fraction would show a percent below the grade's threshold.
        assertEquals(rawCut, status.percentage.fractionToPercentText(rounding = PercentRounding.Truncate))
        val item = StudentStatusItem("s1", "Anna Becker", status)
        assertEquals(text, item.percentText)
        assertEquals(grade, item.gradeName)
    }

    @Test
    fun items_withADamagedGrade_areUnreadable_withoutPercentGradeOrDone() {
        val grades = EvaluationTestFixtures.classGrades.map {
            if (it.studentId == "s1" && it.criterionId == "writing") it.copy(exactPercent = 1.5) else it
        }

        val items = StudentStatusItems.of(evaluation, results(grades = grades))

        assertEquals(StudentGradingStatus.Unreadable(unreadableCount = 1, gradedCount = 1, totalCount = 2), items[0].status)
        assertNull(items[0].percentText)
        assertNull(items[0].gradeName)
        assertEquals(listOf(true, false, false, false), items.map { it.isUnreadable })
        assertEquals(listOf(false, true, false, false), items.map { it.isDone })
    }

    /** Only unreadable grades: still started, so the button says "Continue", and that student is next. */
    @Test
    fun evaluationWithOnlyAnUnreadableGrade_isStarted() {
        val grades = listOf(EvaluationTestFixtures.grade("s2", "speaking", -0.5))
        val state = EvaluationUIState(isLoading = false, students = StudentStatusItems.of(evaluation, results(grades = grades)))
        val untouched = state.copy(students = StudentStatusItems.of(evaluation, results(grades = emptyList())))

        assertTrue(state.isStarted)
        assertFalse(untouched.isStarted)
        assertEquals(0, state.doneCount)
        assertEquals("s1", state.nextStudent?.studentId)
    }
}
