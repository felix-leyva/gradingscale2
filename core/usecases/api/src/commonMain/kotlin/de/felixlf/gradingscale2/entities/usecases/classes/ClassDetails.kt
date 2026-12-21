package de.felixlf.gradingscale2.entities.usecases.classes

import de.felixlf.gradingscale2.entities.models.rubric.SchoolClass
import de.felixlf.gradingscale2.entities.models.rubric.StudentWithClasses
import kotlinx.collections.immutable.ImmutableList

/** Members A–Z with their classes ("Also in …" via otherActiveClasses), the Evaluations card, counts for the header. */
data class ClassDetails(
    val schoolClass: SchoolClass,
    val members: ImmutableList<StudentWithClasses>,
    val evaluations: ImmutableList<ClassEvaluation>,
) {
    val evaluationCount: Int = evaluations.size
    val isUsed: Boolean = evaluationCount > 0
}
