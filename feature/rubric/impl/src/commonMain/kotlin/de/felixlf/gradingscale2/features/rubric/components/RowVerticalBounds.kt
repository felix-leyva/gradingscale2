package de.felixlf.gradingscale2.features.rubric.components

import androidx.compose.runtime.Immutable

@Immutable
internal data class RowVerticalBounds(
    val top: Float,
    val bottom: Float,
    val centerY: Float = (top + bottom) / 2f,
)
