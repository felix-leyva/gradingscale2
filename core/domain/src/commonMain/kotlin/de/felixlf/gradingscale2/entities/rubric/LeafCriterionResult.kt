package de.felixlf.gradingscale2.entities.rubric

/**
 * Computed result for a single leaf criterion (either a sub-criterion or a directly graded main criterion).
 */
data class LeafCriterionResult(
    val criterionId: String,
    /** `0.0..1.0` share of the final grade (`main × sub` for a sub-criterion, `main` for a directly graded main). */
    val effectiveWeight: Double,
    val value: Double?,
    val isExact: Boolean,
    /** The stored grade cannot be read (CriterionGrade.isDamaged): the leaf counts as ungraded. */
    val isDamaged: Boolean = false,
) {
    val isGraded: Boolean = value != null
}
