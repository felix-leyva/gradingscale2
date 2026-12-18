package de.felixlf.gradingscale2.entities.rubric

/**
 * Computed result for a single leaf criterion (either a sub-criterion or a directly graded main criterion).
 */
data class LeafCriterionResult(
    val criterionId: String,
    val effectiveWeight: Double,
    val value: Double?,
    val isExact: Boolean,
) {
    val isGraded: Boolean = value != null
}
