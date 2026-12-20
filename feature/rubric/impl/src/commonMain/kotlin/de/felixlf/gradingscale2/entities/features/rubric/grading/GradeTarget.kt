package de.felixlf.gradingscale2.entities.features.rubric.grading

/** One leaf of one student: the key of the writer's map, so a newer write to the same leaf replaces an older entry. */
internal data class GradeTarget(val studentId: String, val criterionId: String)
