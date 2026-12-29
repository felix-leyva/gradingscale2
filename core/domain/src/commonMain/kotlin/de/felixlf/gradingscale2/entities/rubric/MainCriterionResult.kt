package de.felixlf.gradingscale2.entities.rubric

import de.felixlf.gradingscale2.entities.models.PointedGrade
import kotlinx.collections.immutable.ImmutableList

/**
 * Computed result for a top-level main criterion.
 *
 * Subtotals and [weightedContribution] remain `null` until all child leaf criteria are graded so
 * partially graded categories never look like finished grades (spec §6).
 */
data class MainCriterionResult(
    val criterionId: String,
    /** Main criterion's `0.0..1.0` share of the final grade. */
    val weight: Double,
    val gradedCount: Int,
    val totalCount: Int,
    val subtotalPercentage: Double?,
    val subtotalGrade: PointedGrade?,
    /** `subtotal × weight`: a `0.0..1.0` contribution to the final percentage. */
    val weightedContribution: Double?,
    val leaves: ImmutableList<LeafCriterionResult>,
) {
    val isComplete: Boolean = totalCount > 0 && gradedCount == totalCount
    val damagedCount: Int = leaves.count { it.isDamaged }
    val levelGoneCount: Int = leaves.count { it.isLevelGone }
}
