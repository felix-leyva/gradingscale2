package de.felixlf.gradingscale2.entities.usecases.classes

import de.felixlf.gradingscale2.entities.models.rubric.SchoolClass
import de.felixlf.gradingscale2.entities.models.rubric.Student
import kotlinx.collections.immutable.ImmutableList

/** One class card: students A–Z (names preview), counts stored, and why Delete is disabled (§5.2). */
data class ClassSummary(
    val schoolClass: SchoolClass,
    val students: ImmutableList<Student>,
    val evaluationCount: Int,
) {
    val studentCount: Int = students.size

    /** Delete is disabled while evaluations use the class: "Archive it instead". */
    val isUsed: Boolean = evaluationCount > 0
}
