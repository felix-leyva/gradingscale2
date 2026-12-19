package de.felixlf.gradingscale2.features.rubric.components.descriptors

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Sheet fields and table cells share one input; only their metrics and empty-state fill differ (design). */
internal enum class DescriptorTextAreaStyle(
    val minHeight: Dp,
    val cornerRadius: Dp,
    val horizontalPadding: Dp,
    val verticalPadding: Dp,
) {
    /** Phone sheet: 16/22 sp on raisedCard, dashed outline while empty. */
    Sheet(minHeight = 44.dp, cornerRadius = 4.dp, horizontalPadding = 12.dp, verticalPadding = 8.dp),

    /** Desktop cell: 13/18 sp, dashed outline on background while empty, borderless raisedCard once written. */
    Cell(minHeight = 88.dp, cornerRadius = 8.dp, horizontalPadding = 8.dp, verticalPadding = 6.dp),
}
