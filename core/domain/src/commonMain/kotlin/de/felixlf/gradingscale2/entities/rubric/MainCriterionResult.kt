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
    val weight: Int,
    val gradedCount: Int,
    val totalCount: Int,
    val subtotalPercentage: Double?,
    val subtotalGrade: PointedGrade?,
    val weightedContribution: Double?,
    val leaves: ImmutableList<LeafCriterionResult>,
) {
    val isComplete: Boolean = totalCount > 0 && gradedCount == totalCount
}
