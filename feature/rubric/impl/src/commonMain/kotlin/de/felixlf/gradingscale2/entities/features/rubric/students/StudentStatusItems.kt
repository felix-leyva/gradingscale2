package de.felixlf.gradingscale2.entities.features.rubric.students

import de.felixlf.gradingscale2.entities.models.rubric.Evaluation
import de.felixlf.gradingscale2.entities.rubric.StudentGradingStatus
import de.felixlf.gradingscale2.entities.usecases.rubric.EvaluationResults
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

internal object StudentStatusItems {
    /**
     * Rows in evaluation order. results null → status null; a student missing from non-null results (just added, the
     * results flow lags) → NotStarted, because a new id cannot have grades.
     */
    fun of(evaluation: Evaluation, results: EvaluationResults?): ImmutableList<StudentStatusItem> =
        evaluation.students.map { rosterStudent ->
            val student = rosterStudent.student
            val status = results?.let { known ->
                known.resultForStudent(student.id)?.let { StudentGradingStatus.of(it.result) } ?: StudentGradingStatus.NotStarted
            }
            StudentStatusItem(studentId = student.id, name = student.name, status = status)
        }.toImmutableList()
}
