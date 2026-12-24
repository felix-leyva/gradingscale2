package de.felixlf.gradingscale2.features.rubric.editor

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Two panes need 1152 dp = 2·24 padding + 440 structure + 24 gap + 640 descriptor basis (design flex). Below that the
 * design wraps the descriptor pane under the structure pane, which keeps the table readable at 840 dp (OQ-10).
 */
internal enum class EditRubricDesktopLayoutMode {
    TwoPane,
    Wrapped,
    ;

    /** Width of the descriptor pane when the whole editor is [contentWidth] wide. */
    fun descriptorWidth(contentWidth: Dp): Dp = when (this) {
        TwoPane -> contentWidth - PADDING * 2 - STRUCTURE_WIDTH - GAP
        Wrapped -> contentWidth - PADDING * 2
    }

    companion object {
        val PADDING: Dp = 24.dp
        val GAP: Dp = 24.dp
        val STRUCTURE_WIDTH: Dp = 440.dp
        private val DESCRIPTOR_BASIS: Dp = 640.dp
        val TWO_PANE_MIN: Dp = PADDING * 2 + STRUCTURE_WIDTH + GAP + DESCRIPTOR_BASIS

        fun forContentWidth(contentWidth: Dp): EditRubricDesktopLayoutMode = if (contentWidth >= TWO_PANE_MIN) TwoPane else Wrapped
    }
}
