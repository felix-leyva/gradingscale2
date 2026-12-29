package de.felixlf.gradingscale2.entities.features.account.syncchanges

import de.felixlf.gradingscale2.entities.features.account.common.setAsideGrade
import kotlinx.collections.immutable.persistentListOf
import kotlin.test.Test
import kotlin.test.assertEquals

class SetAsideSummaryTest {
    private fun summaryOf(summary: SetAsideSummary) =
        listOf(summary.hasOneCriterion, summary.criterionName, summary.namesEvaluations)

    @Test
    fun oneCriterionOfOneEvaluation() {
        val grades = persistentListOf(setAsideGrade(studentId = "ada"), setAsideGrade(studentId = "ben"))

        assertEquals(listOf(true, "Style", false), summaryOf(SetAsideSummary(grades)))
    }

    /** Two criteria may have the same name: the ids tell them apart. */
    @Test
    fun severalCriteriaHaveNoName() {
        val grades = persistentListOf(setAsideGrade(criterionId = "c1"), setAsideGrade(criterionId = "c2"))

        assertEquals(listOf(false, null, false), summaryOf(SetAsideSummary(grades)))
    }

    @Test
    fun theNameOfTheOnlyCriterionComesFromAnyGradeWhichHasIt() {
        val grades = persistentListOf(setAsideGrade(studentId = "ada", criterionName = null), setAsideGrade(studentId = "ben"))

        assertEquals(listOf(true, "Style", false), summaryOf(SetAsideSummary(grades)))
        assertEquals(listOf(true, null, false), summaryOf(SetAsideSummary(persistentListOf(setAsideGrade(criterionName = null)))))
    }

    @Test
    fun aBlankNameCountsAsUnknown() {
        val blankFirst = persistentListOf(setAsideGrade(studentId = "ada", criterionName = " "), setAsideGrade(studentId = "ben"))

        assertEquals(listOf(true, "Style", false), summaryOf(SetAsideSummary(blankFirst)))
        assertEquals(listOf(true, null, false), summaryOf(SetAsideSummary(persistentListOf(setAsideGrade(criterionName = "")))))
    }

    @Test
    fun gradesOfTwoEvaluationsNameThem_alsoIfTheyAreCalledTheSame() {
        val grades = persistentListOf(setAsideGrade(evaluationId = "e1"), setAsideGrade(evaluationId = "e2"))

        assertEquals(listOf(true, "Style", true), summaryOf(SetAsideSummary(grades)))
    }
}
