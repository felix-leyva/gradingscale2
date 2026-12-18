package de.felixlf.gradingscale2.entities.rubric

import kotlinx.collections.immutable.ImmutableList

/**
 * Overall validation result for a list of custom levels against a grading scale.
 */
data class CustomLevelsValidationResult(
    val items: ImmutableList<CustomLevelValidationItem>,
    val hasMinimumLevels: Boolean,
) {
    val isValid: Boolean = hasMinimumLevels && items.all { it.isValid }
    val hasSplitGrades: Boolean = items.any { it.splitsAnyGrade }
}
