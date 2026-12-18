package de.felixlf.gradingscale2.entities.rubric

import de.felixlf.gradingscale2.entities.models.rubric.CustomLevel
import kotlinx.collections.immutable.ImmutableList

/**
 * Validation and grade-coverage summary for one [CustomLevel] row.
 */
data class CustomLevelValidationItem(
    val index: Int,
    val level: CustomLevel,
    val startPercent: Int,
    val endPercent: Int,
    val error: CustomLevelError?,
    val fullyCoveredGrades: ImmutableList<RubricLevel>,
    val splitGrades: ImmutableList<RubricLevel>,
) {
    val isValid: Boolean = error == null
    val splitsAnyGrade: Boolean = splitGrades.isNotEmpty()
}
