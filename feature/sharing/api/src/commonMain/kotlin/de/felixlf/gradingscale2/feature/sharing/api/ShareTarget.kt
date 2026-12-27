package de.felixlf.gradingscale2.feature.sharing.api

/** The stored item a teacher shares a copy of. */
sealed interface ShareTarget {
    data class GradeScale(val gradeScaleId: String) : ShareTarget

    data class Rubric(val rubricId: String) : ShareTarget
}
