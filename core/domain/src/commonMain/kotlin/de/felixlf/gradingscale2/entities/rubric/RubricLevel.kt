package de.felixlf.gradingscale2.entities.rubric

import de.felixlf.gradingscale2.entities.models.Grade

/**
 * A concrete grading column covering `[startPercent, endPercent]` as `0.0..1.0` fractions.
 *
 * Ranges keep the spec §6 inclusive rule with a [Levels.LEVEL_STEP] (one percentage point) gap below the level above.
 * One-per-grade levels still quantize scale thresholds to whole percents and anchor the lowest grade at `0.0`, so
 * levels partition `0.0..1.0` without gaps and their midpoints (including the Lena worked example) stay exactly as
 * before. Computed student results keep full precision when passed to `GradeScale.gradeByPercentageOrNull`.
 */
data class RubricLevel(
    val key: String,
    val name: String,
    val startPercent: Double,
    val endPercent: Double,
    val grade: Grade? = null,
    val midpoint: Double = (startPercent + endPercent) / 2.0,
) {
    init {
        // Range checks alone also reject NaN and ±∞ (every comparison with NaN is false).
        require(startPercent in 0.0..1.0) { "startPercent must be in 0.0..1.0, was $startPercent" }
        require(endPercent in startPercent..1.0) { "endPercent ($endPercent) must be in $startPercent..1.0" }
        require(midpoint.isFinite() && midpoint in 0.0..1.0) {
            "midpoint must be finite and in 0.0..1.0, was $midpoint"
        }
    }
}
