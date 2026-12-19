package de.felixlf.gradingscale2.features.rubric.components.levels

import de.felixlf.gradingscale2.entities.rubric.CustomLevelError
import kotlinx.collections.immutable.ImmutableList

/** One editable custom level. Coverage comes straight from CustomLevelValidationItem (logic from 04). */
internal data class CustomLevelRow(
    val id: String,
    /** 1-based position: the ramp badge text and the a11y "level 1". */
    val number: Int,
    /** Index for rubricColors.levelRampColor, which wraps like the design's shade(i). */
    val rampIndex: Int,
    val name: String,
    /** Raw start × 100, so a typed 120 stays 120 and its "Must be 100% or less" error makes sense. */
    val startInput: Int,
    /** The last row shows a fixed "0" instead of a field. */
    val isLast: Boolean,
    /** Clamped, whole percents (roundToInt absorbs ulp ends such as 0.9299999999999999). */
    val rangeStart: Int,
    val rangeEnd: Int,
    val error: CustomLevelError?,
    /** Best first. */
    val fullyCoveredGradeNames: ImmutableList<String>,
    val splitGrades: ImmutableList<GradeLevelRow>,
) {
    val hasError: Boolean = error != null
    val splitsGrade: Boolean = splitGrades.isNotEmpty()
}
