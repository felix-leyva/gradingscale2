package de.felixlf.gradingscale2.features.rubric.components.descriptors

import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.features.rubric.components.CriteriaTreeLayout
import de.felixlf.gradingscale2.uicomponents.rubric.fontScaledSize

/** The margin of a cell and the padding of the field in it, on both sides. */
private val CELL_PADDINGS: Dp = (DescriptorTableCellMargin + DescriptorTextAreaStyle.Cell.horizontalPadding) * 2

/**
 * Room for the usual words of up to 12 letters. Measured at 13 sp: "satisfactory" needs 69 to 79 dp and "vocabulary" 65 to
 * 74 dp, the most with the desktop's widest font. Narrower columns break them ("vocabula / ry").
 */
private val USUAL_WORD_WIDTH: Dp = 80.dp

/**
 * How [DescriptorEditor] shows the descriptors in a place that is [width] wide: a table only where every one of the
 * [levelCount] columns holds usual words, else one criterion after the other as on the phone, also inside a desktop
 * [screenLayout]. With six grades the table starts at 848 dp of width in the wizard and at 816 dp in the editor.
 */
@Composable
internal fun descriptorLayout(
    screenLayout: CriteriaTreeLayout,
    width: Dp,
    levelCount: Int,
    widths: DescriptorTableWidths,
): CriteriaTreeLayout {
    val minCell = CELL_PADDINGS + fontScaledSize(USUAL_WORD_WIDTH)
    val showsTable = screenLayout == CriteriaTreeLayout.Desktop && widths.cellWidth(width, levelCount) >= minCell
    return if (showsTable) CriteriaTreeLayout.Desktop else CriteriaTreeLayout.Phone
}
