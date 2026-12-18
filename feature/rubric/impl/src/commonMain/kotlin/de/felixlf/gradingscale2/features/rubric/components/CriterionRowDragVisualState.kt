package de.felixlf.gradingscale2.features.rubric.components

import androidx.compose.runtime.Immutable

@Immutable
internal data class CriterionRowDragVisualState(
    val isDragging: Boolean,
    val isDropTarget: Boolean,
)
