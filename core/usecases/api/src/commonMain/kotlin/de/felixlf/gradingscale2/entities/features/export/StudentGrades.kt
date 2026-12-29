package de.felixlf.gradingscale2.entities.features.export

import de.felixlf.gradingscale2.entities.models.rubric.RosterStudent
import kotlinx.collections.immutable.ImmutableList

data class StudentGrades(
    val rosterStudent: RosterStudent,
    /** One entry per [EvaluationGrades.criteria]; null = not graded, or not readable. */
    val levelNames: ImmutableList<String?>,
    /** Null until every criterion is graded: a provisional result is not a grade. */
    val percentage: Double?,
    val gradeName: String?,
)
