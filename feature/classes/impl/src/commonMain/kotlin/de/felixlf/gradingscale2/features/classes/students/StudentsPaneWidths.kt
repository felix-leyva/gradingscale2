package de.felixlf.gradingscale2.features.classes.students

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Widths of the table and panel row, from the canvas (table flex 2 1 480px, panel flex 1 1 340px, min 300px). Beyond
 * both bases the extra space is shared 2 : 1; below them the table gives way first, but never under [TableMinWidth]
 * (avatar, gap and a ~150 dp name, so names break only between words). When even that does not fit, the panel goes
 * below the table (null).
 */
internal object StudentsPaneWidths {
    val Gap = 24.dp
    val TableMinWidth = 230.dp
    val PanelMinWidth = 300.dp
    private val TableBasis = 480.dp
    private val PanelBasis = 340.dp

    /** The side panel's width for [available] row width, or null when the panel must go below the table. */
    fun sidePanelWidth(available: Dp): Dp? = when {
        available < TableMinWidth + Gap + PanelMinWidth -> null
        available >= TableBasis + Gap + PanelBasis -> PanelBasis + (available - TableBasis - Gap - PanelBasis) / 3
        else -> maxOf(PanelMinWidth, available - Gap - TableBasis)
    }
}
