package de.felixlf.gradingscale2.entities.features.rubric.students

import de.felixlf.gradingscale2.entities.models.rubric.Evaluation
import de.felixlf.gradingscale2.entities.models.rubric.RosterStudent
import de.felixlf.gradingscale2.entities.rubric.RosterOrder
import de.felixlf.gradingscale2.entities.rubric.StudentGradingStatus
import de.felixlf.gradingscale2.entities.settings.ResultRounding
import de.felixlf.gradingscale2.entities.usecases.rubric.EvaluationResults
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

/**
 * The one student list of an evaluation: details, evaluation list counts, student pickers, position and Previous / Next
 * all take it from here, so no two screens disagree on who is listed or in which order.
 */
internal object StudentStatusItems {
    /**
     * Rows in [RosterOrder]; leavers without a grade are left out, except [keepStudentId] (open in grading). results null
     * → status null and every row kept; a student missing from non-null results (just added, the results flow lags) →
     * NotStarted, because a new id cannot have grades.
     */
    fun of(
        evaluation: Evaluation,
        results: EvaluationResults?,
        rounding: ResultRounding,
        keepStudentId: String? = null,
    ): ImmutableList<StudentStatusItem> = roster(evaluation, results, keepStudentId)
        .map { itemOf(it, results, rounding) }
        .toImmutableList()

    /** The ids of [of] in its order, for a step to the next student. */
    fun idsOf(evaluation: Evaluation, results: EvaluationResults?, keepStudentId: String?): ImmutableList<String> =
        roster(evaluation, results, keepStudentId).map { it.student.id }.toImmutableList()

    private fun roster(evaluation: Evaluation, results: EvaluationResults?, keepStudentId: String?): ImmutableList<RosterStudent> =
        RosterOrder.of(evaluation.students, results?.gradedStudentIds, keepStudentId)

    private fun itemOf(rosterStudent: RosterStudent, results: EvaluationResults?, rounding: ResultRounding): StudentStatusItem {
        val student = rosterStudent.student
        val status = results?.let { known ->
            known.resultForStudent(student.id)?.let { StudentGradingStatus.of(it.result) } ?: StudentGradingStatus.NotStarted
        }
        return StudentStatusItem(
            studentId = student.id,
            name = student.name,
            status = status,
            percentText = (status as? StudentGradingStatus.Complete)?.let { rounding.percentText(it.percentage, results.gradeScale) },
            hasLeftClass = rosterStudent.leftClass,
        )
    }
}
