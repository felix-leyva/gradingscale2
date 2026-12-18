package de.felixlf.gradingscale2.features.rubric.components

import androidx.compose.runtime.Immutable

@Immutable
internal data class PositionedCriteriaRow(
    val row: CriteriaTreeRow,
    val bounds: RowVerticalBounds,
)
