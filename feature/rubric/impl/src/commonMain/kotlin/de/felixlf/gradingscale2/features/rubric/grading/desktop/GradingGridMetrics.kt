package de.felixlf.gradingscale2.features.rubric.grading.desktop

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** The board's grid CSS (`190px repeat(n, minmax(140px, 1fr))`, `min-width: 190 + n·148`) in one tested place. */
internal object GradingGridMetrics {
    val FIRST_COLUMN_WIDTH: Dp = 190.dp
    val MIN_CELL_WIDTH: Dp = 148.dp

    /** Below this viewport width the grid scrolls sideways with [MIN_CELL_WIDTH] cells; above, cells share the extra width. */
    fun minContentWidth(columnCount: Int): Dp = FIRST_COLUMN_WIDTH + MIN_CELL_WIDTH * columnCount
}
