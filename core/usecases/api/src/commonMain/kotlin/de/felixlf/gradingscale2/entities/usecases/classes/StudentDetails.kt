package de.felixlf.gradingscale2.entities.usecases.classes

import de.felixlf.gradingscale2.entities.models.rubric.ClassRef
import de.felixlf.gradingscale2.entities.models.rubric.Student
import kotlinx.collections.immutable.ImmutableList

/**
 * [gradedEvaluationCount] ("grades in 2 evaluations") counts evaluations with at least one stored grade of the student:
 * the same rule the delete confirmation and DeletedStudent use, so the numbers never disagree.
 */
data class StudentDetails(
    val student: Student,
    val classes: ImmutableList<ClassRef>,
    val evaluations: ImmutableList<StudentEvaluationSummary>,
) {
    val gradedEvaluationCount: Int = evaluations.count { it.hasGrades }
}
