package de.felixlf.gradingscale2.entities.usecases.rubric

import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.rubric.Evaluation
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import kotlinx.collections.immutable.ImmutableList

/**
 * Computed results for all students in an [evaluation].
 * Results are always computed dynamically from stored [CriterionGrade]s, never persisted.
 */
data class EvaluationResults(
    val evaluation: Evaluation,
    val rubric: Rubric,
    val gradeScale: GradeScale,
    val studentResults: ImmutableList<StudentEvaluationResult>,
) {
    fun resultForStudent(studentId: String): StudentEvaluationResult? =
        studentResults.firstOrNull { it.student.id == studentId }
}
