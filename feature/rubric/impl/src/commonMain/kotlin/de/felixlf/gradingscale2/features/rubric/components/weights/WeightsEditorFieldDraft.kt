package de.felixlf.gradingscale2.features.rubric.components.weights

/**
 * Uncommitted text, validation error, or post-revert notice tracked per criterion index while
 * editing or displaying a revert banner. Mapped into flattened fields on [WeightsEditorItemState].
 */
internal data class WeightsEditorFieldDraft(
    val text: String,
    val error: WeightsEditorFieldError?,
    val revertNotice: WeightsEditorRevertNotice?,
)
