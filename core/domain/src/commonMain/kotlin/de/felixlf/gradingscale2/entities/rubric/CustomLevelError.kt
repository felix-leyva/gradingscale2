package de.felixlf.gradingscale2.entities.rubric

/**
 * Validation errors for a custom level's `startPercent`. Payloads are `0.0..1.0` fractions; offending values are
 * reported raw (unclamped) so the UI can show exactly what the teacher entered.
 */
sealed interface CustomLevelError {
    data class ExceedsMaximum(val maxPercent: Double = 1.0) : CustomLevelError

    data class MustStartBelowAbove(val aboveStartPercent: Double) : CustomLevelError

    data class MustStartAboveBelow(val belowStartPercent: Double) : CustomLevelError

    data class LastLevelMustStartAtZero(val actualStartPercent: Double) : CustomLevelError
}
