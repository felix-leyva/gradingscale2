package de.felixlf.gradingscale2.entities.rubric

import de.felixlf.gradingscale2.entities.models.Grade
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.PointedGrade
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.models.rubric.CriterionGrade
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import kotlinx.collections.immutable.persistentListOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

class StudentGradingStatusTest {

    private val germanScale = GradeScale(
        id = "de",
        gradeScaleName = "German grades 1–6",
        totalPoints = 100.0,
        grades = persistentListOf(
            Grade(namedGrade = "1", percentage = 0.92, idOfGradeScale = "de", nameOfScale = "de", uuid = "de-1"),
            Grade(namedGrade = "2", percentage = 0.81, idOfGradeScale = "de", nameOfScale = "de", uuid = "de-2"),
            Grade(namedGrade = "3", percentage = 0.67, idOfGradeScale = "de", nameOfScale = "de", uuid = "de-3"),
            Grade(namedGrade = "4", percentage = 0.50, idOfGradeScale = "de", nameOfScale = "de", uuid = "de-4"),
            Grade(namedGrade = "5", percentage = 0.30, idOfGradeScale = "de", nameOfScale = "de", uuid = "de-5"),
            Grade(namedGrade = "6", percentage = 0.00, idOfGradeScale = "de", nameOfScale = "de", uuid = "de-6"),
        ),
    )

    private val flatRubric = Rubric(
        id = "r-oral",
        name = "Oral exam, year 9",
        gradeScaleId = "de",
        criteria = persistentListOf(Criterion(id = "speaking", name = "Speaking", weight = 0.5), Criterion("writing", "Writing", 0.5)),
    )

    private fun grade(student: String, criterion: String, exact: Double) =
        CriterionGrade(evaluationId = "e1", studentId = student, criterionId = criterion, levelKey = "de-1", exactPercent = exact)

    private fun statusOf(vararg grades: CriterionGrade, rubric: Rubric = flatRubric): StudentGradingStatus =
        StudentGradingStatus.of(RubricCalculator.calculate(rubric, germanScale, persistentListOf(*grades)))

    @Test
    fun of_mapsFinalProvisionalAndEmptyResults() {
        val anna = assertIs<StudentGradingStatus.Complete>(statusOf(grade("anna", "speaking", 0.9), grade("anna", "writing", 0.854)))
        assertEquals(0.877, anna.percentage, 1e-12)
        assertEquals("2", anna.grade?.namedGrade)

        val jonas = assertIs<StudentGradingStatus.Complete>(statusOf(grade("jonas", "speaking", 0.742), grade("jonas", "writing", 0.742)))
        assertEquals(0.742, jonas.percentage, 1e-12)
        assertEquals("3", jonas.grade?.namedGrade)

        assertEquals(StudentGradingStatus.InProgress(gradedCount = 1, totalCount = 2), statusOf(grade("lena", "speaking", 0.88)))
        assertEquals(StudentGradingStatus.NotStarted, statusOf())
    }

    @Test
    fun of_rubricWithoutLeaves_isNotStarted() {
        val empty = flatRubric.copy(criteria = persistentListOf())
        assertEquals(StudentGradingStatus.NotStarted, statusOf(rubric = empty))
    }

    @Test
    fun of_finalWithoutPercentage_isInProgressWithAllCounted() {
        val result = RubricResult(persistentListOf(), gradedLeafCount = 3, totalLeafCount = 3, finalPercentage = null, finalGrade = null)
        assertEquals(StudentGradingStatus.InProgress(gradedCount = 3, totalCount = 3), StudentGradingStatus.of(result))
    }

    @Test
    fun of_completeWithoutGradeBand_keepsNullGrade() {
        val result = RubricResult(persistentListOf(), gradedLeafCount = 2, totalLeafCount = 2, finalPercentage = 0.5, finalGrade = null)
        val status = assertIs<StudentGradingStatus.Complete>(StudentGradingStatus.of(result))
        assertEquals(0.5, status.percentage)
        assertNull(status.grade)
    }

    @Test
    fun of_completeKeepsTheGivenGrade() {
        val pointed = PointedGrade(germanScale.grades[1], germanScale.totalPoints)
        val result = RubricResult(persistentListOf(), gradedLeafCount = 1, totalLeafCount = 1, finalPercentage = 0.85, finalGrade = pointed)
        assertEquals(StudentGradingStatus.Complete(0.85, pointed), StudentGradingStatus.of(result))
    }

    @Test
    fun of_oneLeafShortOfFinal_isInProgress_andZeroGradedIsNotStarted() {
        val oneShort = RubricResult(persistentListOf(), gradedLeafCount = 2, totalLeafCount = 3, finalPercentage = 0.7, finalGrade = null)
        val inProgress = assertIs<StudentGradingStatus.InProgress>(StudentGradingStatus.of(oneShort))
        assertEquals(2, inProgress.gradedCount)
        assertEquals(3, inProgress.totalCount)
        val none = RubricResult(persistentListOf(), gradedLeafCount = 0, totalLeafCount = 3, finalPercentage = null, finalGrade = null)
        assertEquals(StudentGradingStatus.NotStarted, StudentGradingStatus.of(none))
    }

    @Test
    fun of_damagedGrade_isUnreadableWhateverElseIsGraded() {
        assertEquals(
            StudentGradingStatus.Unreadable(unreadableCount = 1, gradedCount = 1, totalCount = 2),
            statusOf(grade("lena", "speaking", 0.88), grade("lena", "writing", 1.5)),
        )
        // Never "Not started".
        assertEquals(
            StudentGradingStatus.Unreadable(unreadableCount = 2, gradedCount = 0, totalCount = 2),
            statusOf(grade("lena", "speaking", -0.5), grade("lena", "writing", Double.POSITIVE_INFINITY)),
        )
    }

    @Test
    fun of_goneLevel_isNeverNotStarted() {
        fun gone(criterion: String) = CriterionGrade("e1", "lena", criterion, levelKey = "gone")

        assertEquals(StudentGradingStatus.InProgress(gradedCount = 0, totalCount = 2), statusOf(gone("speaking")))
        assertEquals(StudentGradingStatus.InProgress(gradedCount = 0, totalCount = 2), statusOf(gone("speaking"), gone("writing")))
        assertEquals(
            StudentGradingStatus.InProgress(gradedCount = 1, totalCount = 2),
            statusOf(grade("lena", "speaking", 0.88), gone("writing")),
        )
        assertEquals(
            StudentGradingStatus.Unreadable(unreadableCount = 1, gradedCount = 0, totalCount = 2),
            statusOf(gone("speaking"), grade("lena", "writing", 1.5)),
        )
    }
}
