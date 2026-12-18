package de.felixlf.gradingscale2.entities.models.rubric

import kotlinx.serialization.Serializable

/**
 * A teacher-defined performance level used with [LevelMode.Custom]. [startPercent] is a `0.0..1.0` fraction (same
 * convention as `Grade.percentage` and [CriterionGrade.exactPercent]), so a 1/3 split is exact. Range and order are
 * reported by `Levels.validateCustomLevels` as typed errors rather than thrown, because the values are user input.
 */
@Serializable
data class CustomLevel(
    val id: String,
    val name: String,
    val startPercent: Double,
) {
    init {
        // NaN would silently fail every ordering comparison in validation, so it is a programmer error here.
        require(startPercent.isFinite()) { "CustomLevel startPercent must be finite, was $startPercent" }
    }
}
