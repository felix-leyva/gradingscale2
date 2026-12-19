package de.felixlf.gradingscale2.features.rubric.components.weights

/**
 * Result of parsing a raw whole-number weight input against the item's current lock-constrained cap.
 */
internal sealed interface WeightsEditorFieldValidation {
    data class Valid(
        val percent: Int,
    ) : WeightsEditorFieldValidation

    data class Invalid(
        val error: WeightsEditorFieldError,
    ) : WeightsEditorFieldValidation
}
