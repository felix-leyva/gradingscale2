package de.felixlf.gradingscale2.entities.rubric

import de.felixlf.gradingscale2.entities.models.rubric.CustomLevel
import kotlinx.collections.immutable.ImmutableList

/**
 * Validation and grade-coverage summary for one [CustomLevel] row, as `0.0..1.0` fractions.
 *
 * [startPercent] is the RAW start the teacher entered (so an out-of-range value stays visible next to its error);
 * the start clamped to `0.0..1.0` is used only for range and coverage. [endPercent] comes from the same helper as
 * [RubricLevel.endPercent], so validation never shows a range that level resolution would not produce.
 */
data class CustomLevelValidationItem(
    val index: Int,
    val level: CustomLevel,
    val startPercent: Double,
    val endPercent: Double,
    val error: CustomLevelError?,
    val fullyCoveredGrades: ImmutableList<RubricLevel>,
    val splitGrades: ImmutableList<RubricLevel>,
) {
    val isValid: Boolean = error == null
    val splitsAnyGrade: Boolean = splitGrades.isNotEmpty()
}
