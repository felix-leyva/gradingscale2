package de.felixlf.gradingscale2.entities.rubric

import de.felixlf.gradingscale2.entities.models.PointedGrade
import kotlinx.collections.immutable.ImmutableList

/**
 * Computed overall result for a student's grades on a rubric.
 */
data class RubricResult(
    val mainCriteria: ImmutableList<MainCriterionResult>,
    val gradedLeafCount: Int,
    val totalLeafCount: Int,
    val finalPercentage: Double?,
    val finalGrade: PointedGrade?,
) {
    val isFinal: Boolean = totalLeafCount > 0 && gradedLeafCount == totalLeafCount
    val isProvisional: Boolean = gradedLeafCount > 0 && !isFinal
    val damagedCount: Int = mainCriteria.sumOf { it.damagedCount }
    val levelGoneCount: Int = mainCriteria.sumOf { it.levelGoneCount }
}
