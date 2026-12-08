package de.felixlf.gradingscale2.entities.rubric

/**
 * Validation errors for a custom level's `startPercent`.
 */
sealed interface CustomLevelError {
    data class ExceedsMaximum(val maxPercent: Int = 100) : CustomLevelError

    data class MustStartBelowAbove(val aboveStartPercent: Int) : CustomLevelError

    data class MustStartAboveBelow(val belowStartPercent: Int) : CustomLevelError

    data class LastLevelMustStartAtZero(val actualStartPercent: Int) : CustomLevelError
}
