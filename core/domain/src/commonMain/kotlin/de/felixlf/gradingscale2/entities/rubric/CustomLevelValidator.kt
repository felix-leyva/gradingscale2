package de.felixlf.gradingscale2.entities.rubric

import de.felixlf.gradingscale2.entities.models.rubric.CustomLevel
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlin.math.abs

/**
 * Validates one custom level row (spec §5.4) and finds the grades it fully covers or splits.
 *
 * Starts are `0.0..1.0` fractions, so every rule compares with [WeightMath.EPSILON] tolerance: user-entered or
 * computed values such as `0.3 − 2e-9` or `0.35 − 0.01 = 0.33999999999999997` must not flip a verdict through
 * IEEE-754 noise, while genuine near-duplicates (`0.5` vs `0.5 − 1e-12` still violates the [Levels.LEVEL_STEP] gap)
 * are still rejected.
 */
internal object CustomLevelValidator {
    private const val EPSILON: Double = WeightMath.EPSILON

    fun validateItem(
        levels: ImmutableList<CustomLevel>,
        index: Int,
        gradeLevels: ImmutableList<RubricLevel>,
    ): CustomLevelValidationItem {
        val level = levels[index]
        val clampedStart = level.startPercent.coerceIn(0.0, 1.0)
        val clampedAboveStart = if (index == 0) null else levels[index - 1].startPercent.coerceIn(0.0, 1.0)
        val endPercent = Levels.customLevelEnd(clampedStart, clampedAboveStart)
        val error = levelError(levels, index, level.startPercent)
        val coverable = if (error == null) gradeLevels else persistentListOf()
        return CustomLevelValidationItem(
            index = index,
            level = level,
            startPercent = level.startPercent,
            endPercent = endPercent,
            error = error,
            fullyCoveredGrades = coverable.filter { it.isFullyWithin(clampedStart, endPercent) }.toImmutableList(),
            splitGrades = coverable.filter { it.isSplitBy(clampedStart, endPercent) }.toImmutableList(),
        )
    }

    private fun levelError(
        levels: ImmutableList<CustomLevel>,
        index: Int,
        startPercent: Double,
    ): CustomLevelError? {
        if (index == levels.lastIndex) {
            return if (abs(startPercent) > EPSILON) CustomLevelError.LastLevelMustStartAtZero(startPercent) else null
        }
        val belowStart = if (index + 1 == levels.lastIndex) 0.0 else maxOf(0.0, levels[index + 1].startPercent)
        return when {
            startPercent > 1.0 + EPSILON -> CustomLevelError.ExceedsMaximum()
            index > 0 && startPercent > levels[index - 1].startPercent - Levels.LEVEL_STEP + EPSILON ->
                CustomLevelError.MustStartBelowAbove(levels[index - 1].startPercent)
            belowStart < 1.0 && startPercent < belowStart + Levels.LEVEL_STEP - EPSILON ->
                CustomLevelError.MustStartAboveBelow(belowStart)
            else -> null
        }
    }

    private fun RubricLevel.isFullyWithin(start: Double, end: Double): Boolean =
        startPercent >= start - EPSILON && endPercent <= end + EPSILON

    private fun RubricLevel.overlaps(start: Double, end: Double): Boolean =
        startPercent <= end + EPSILON && endPercent >= start - EPSILON

    private fun RubricLevel.isSplitBy(start: Double, end: Double): Boolean =
        overlaps(start, end) && !isFullyWithin(start, end)
}
