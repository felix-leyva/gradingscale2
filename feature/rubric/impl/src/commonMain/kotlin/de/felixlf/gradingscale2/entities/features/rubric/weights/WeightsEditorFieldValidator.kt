package de.felixlf.gradingscale2.entities.features.rubric.weights

import kotlinx.collections.immutable.ImmutableList

/**
 * Pure whole-number and lock-ceiling validator for sibling percentage text input.
 */
internal object WeightsEditorFieldValidator {
    fun validate(
        rawText: String,
        index: Int,
        locks: ImmutableList<Boolean>,
        displayPercents: ImmutableList<Int>,
    ): Result {
        val lockedOthersPercent = displayPercents.indices
            .filter { otherIndex -> otherIndex != index && locks[otherIndex] }
            .sumOf { otherIndex -> displayPercents[otherIndex] }
        val maxAllowed = (100 - lockedOthersPercent).coerceIn(0, 100)

        val trimmed = rawText.trim()
        if (trimmed.length !in 1..3 || !trimmed.all { it in '0'..'9' }) {
            return Result.Invalid(
                WeightFieldFeedback.InvalidReason.NotWholeNumberInRange(maxAllowed),
            )
        }
        val parsed = trimmed.toInt()
        if (parsed <= maxAllowed) {
            return Result.Valid(parsed)
        }
        val reason = if (lockedOthersPercent > 0) {
            WeightFieldFeedback.InvalidReason.ExceedsLockedMax(
                maxAllowed = maxAllowed,
                lockedPercent = lockedOthersPercent,
            )
        } else {
            WeightFieldFeedback.InvalidReason.ExceedsMaxHundred
        }
        return Result.Invalid(reason)
    }

    sealed interface Result {
        data class Valid(
            val percent: Int,
        ) : Result

        data class Invalid(
            val reason: WeightFieldFeedback.InvalidReason,
        ) : Result
    }
}
