package de.felixlf.gradingscale2.features.rubric.components.descriptors

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Column widths per host (design): the wizard grid gives the criterion column and fixed cells more room. */
internal data class DescriptorTableWidths(
    val firstColumn: Dp,
    /** Used only above 7 levels, when cells stop filling the width and the table scrolls sideways. */
    val fixedCell: Dp,
) {
    /** Width of one level's column in a table of [tableWidth]. */
    fun cellWidth(tableWidth: Dp, levelCount: Int): Dp =
        if (DescriptorEditorModel.scrollsHorizontally(levelCount)) fixedCell else (tableWidth - firstColumn) / levelCount.coerceAtLeast(1)

    companion object {
        val Editor: DescriptorTableWidths = DescriptorTableWidths(firstColumn = 168.dp, fixedCell = 150.dp)
        val Wizard: DescriptorTableWidths = DescriptorTableWidths(firstColumn = 200.dp, fixedCell = 156.dp)
    }
}
