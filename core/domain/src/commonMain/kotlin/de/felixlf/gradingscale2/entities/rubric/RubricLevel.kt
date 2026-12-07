package de.felixlf.gradingscale2.entities.rubric

import de.felixlf.gradingscale2.entities.models.Grade

/**
 * A concrete grading column resolved to an integer-percent range `[startPercent, endPercent]`.
 *
 * All platforms quantize scale thresholds to integer percentages and anchor the lowest grade at `0`
 * so levels partition `0..100` without gaps (even on continuous scales or scales whose lowest
 * grade starts above `0 %`), matching the spec §6 calculation rule. Computed student results keep
 * full `0.0..1.0` precision when passed to `GradeScale.gradeByPercentageOrNull`.
 */
data class RubricLevel(
    val key: String,
    val name: String,
    val startPercent: Int,
    val endPercent: Int,
    val grade: Grade? = null,
    val midpoint: Double = (startPercent + endPercent) / 200.0,
) {
    init {
        require(startPercent in 0..100) { "startPercent must be in 0..100, was $startPercent" }
        require(endPercent in startPercent..100) {
            "endPercent ($endPercent) must be in $startPercent..100"
        }
        require(midpoint.isFinite() && midpoint in 0.0..1.0) {
            "midpoint must be finite and in 0.0..1.0, was $midpoint"
        }
    }

    val midpointPercent: Double = midpoint * 100.0
}
