package de.felixlf.gradingscale2.entities.features.rubric.weights

import androidx.compose.runtime.Immutable

/**
 * Typed validation and revert outcomes emitted by [WeightsEditorReducer] and rendered to
 * localized Compose resources in UI rows, keeping English UI strings out of domain/state logic.
 */
@Immutable
internal sealed interface WeightFieldFeedback {
    /** Structured reason an input failed whole-number or lock-ceiling validation. */
    @Immutable
    sealed interface InvalidReason {
        /** Input is a valid whole number exceeding `100 - sum(lockedOthers)` while siblings are locked. */
        @Immutable
        data class ExceedsLockedMax(
            val maxAllowed: Int,
            val lockedPercent: Int,
        ) : InvalidReason

        /** Input is a 1-3 digit whole number exceeding 100 with no locks active. */
        data object ExceedsMaxHundred : InvalidReason

        /** Input is blank, decimal, negative, non-numeric, or has more than 3 digits. */
        @Immutable
        data class NotWholeNumberInRange(
            val maxAllowed: Int,
        ) : InvalidReason
    }

    /** Shown immediately (red border + reason) while the user types invalid input. */
    @Immutable
    data class ImmediateError(
        val reason: InvalidReason,
    ) : WeightFieldFeedback

    /** Shown after 1.5 s debounce or blur/Enter when invalid input reverts to [previousPercent]. */
    @Immutable
    data class Reverted(
        val previousPercent: Int,
        val reason: InvalidReason,
    ) : WeightFieldFeedback
}
