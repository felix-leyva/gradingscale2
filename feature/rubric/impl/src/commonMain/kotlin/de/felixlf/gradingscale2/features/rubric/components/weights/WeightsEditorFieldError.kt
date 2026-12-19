package de.felixlf.gradingscale2.features.rubric.components.weights

import androidx.compose.runtime.Immutable

/**
 * Semantic validation failures mapped to localized Compose resources in `WeightsEditorTexts`
 * so domain and UIModel code stay free of UI strings.
 */
@Immutable
internal sealed interface WeightsEditorFieldError {
    /** Entered value exceeded [maxPercent] while [lockedPercent] > 0 (`maxPercent < 100`). */
    data class MaxExceeded(
        val maxPercent: Int,
        val lockedPercent: Int,
    ) : WeightsEditorFieldError

    /** Entered value exceeded 100 when no sibling weight is locked (`lockedPercent == 0`). */
    data object Max100Exceeded : WeightsEditorFieldError

    /** Input failed `^\d{1,3}$` (blank, signed, fractional, non-numeric, or overflow). */
    data class InvalidWholeNumber(
        val maxPercent: Int,
    ) : WeightsEditorFieldError
}
