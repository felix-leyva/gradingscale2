package de.felixlf.gradingscale2.features.rubric.components.weights

import androidx.compose.runtime.Immutable

/**
 * Render-ready state for a single sibling criterion row in the weights editor.
 */
@Immutable
internal data class WeightsEditorItemState(
    val index: Int,
    val id: String,
    val name: String,
    val weight: Double,
    val displayPercent: Int,
    val maxPercent: Int,
    val lockedPercent: Int,
    val isLocked: Boolean,
    val canEdit: Boolean,
    val canToggleLock: Boolean,
    val isFocused: Boolean,
    val fieldText: String,
    val fieldError: WeightsEditorFieldError?,
    val revertNotice: WeightsEditorRevertNotice?,
)
