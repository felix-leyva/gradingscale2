package de.felixlf.gradingscale2.features.rubric.components

import androidx.compose.runtime.Immutable

@Immutable
internal data class CriteriaDragCallbacks(
    val onMoveUp: () -> Unit,
    val onMoveDown: () -> Unit,
    val onDragStart: () -> Unit,
    val onDragDelta: (Float) -> Unit,
    val onDragEnd: () -> Unit,
    val onDragCancel: () -> Unit,
)
