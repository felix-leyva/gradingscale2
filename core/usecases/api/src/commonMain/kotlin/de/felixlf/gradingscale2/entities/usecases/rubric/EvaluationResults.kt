package de.felixlf.gradingscale2.entities.usecases.rubric

import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.rubric.Evaluation
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.toImmutableSet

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
    /** Students with at least one grade: RosterOrder hides only leavers who are not among them. */
    val gradedStudentIds: ImmutableSet<String> = studentResults.filter { it.grades.isNotEmpty() }.map { it.student.id }.toImmutableSet()

    fun resultForStudent(studentId: String): StudentEvaluationResult? =
        studentResults.firstOrNull { it.student.id == studentId }
}
