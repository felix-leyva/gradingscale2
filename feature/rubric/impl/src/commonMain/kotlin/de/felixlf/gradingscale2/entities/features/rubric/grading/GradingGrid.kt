package de.felixlf.gradingscale2.entities.features.rubric.grading

import kotlinx.collections.immutable.ImmutableList

/** Board `manyCols`: above this many columns the hint line appears. */
private const val MANY_COLUMNS = 7

/** The desktop grid of one student, built from the same items as the phone cards, so both show one calculation. */
internal data class GradingGrid(
    val axesSwapped: Boolean,
    /** Column headers after the sticky corner: levels (criteria in rows) or leaves (swapped). */
    val columns: ImmutableList<GradingGridHeader>,
    val rows: ImmutableList<GradingGridRow>,
) {
    /** Board `manyCols` (> 7 columns) → the "scroll sideways" hint. Whether the grid scrolls depends on the width. */
    val isManyColumns: Boolean = columns.size > MANY_COLUMNS
}
