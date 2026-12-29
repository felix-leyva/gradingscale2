package de.felixlf.gradingscale2.features.gradeexport

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.entities.features.export.TableCell
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.rubricColors
import de.felixlf.gradingscale2.utils.localizedDecimals

private val CellPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
private val CellMaxWidth = 200.dp

/**
 * One cell with the line below it. Its text is cut, not wrapped, so that the rows stay easy to follow; the file has it whole.
 * [wraps] is for the names of the rows, whose column is narrowed where the view is small.
 */
@Composable
internal fun GradeTableCell(
    cell: TableCell,
    isHeader: Boolean,
    hasLineBelow: Boolean,
    modifier: Modifier = Modifier,
    wraps: Boolean = false,
) {
    val lineColor = MaterialTheme.colorScheme.outlineVariant
    val background = if (isHeader) MaterialTheme.colorScheme.surfaceContainer else MaterialTheme.rubricColors.raisedCard
    Text(
        // Only a number follows the device, as in the file and the copied table.
        text = if (cell is TableCell.Number) cell.text.localizedDecimals() else cell.text,
        style = MaterialTheme.typography.bodySmall.copy(fontWeight = if (isHeader) FontWeight.SemiBold else FontWeight.Normal),
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = if (wraps) Int.MAX_VALUE else 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
            .drawBehind {
                drawRect(background)
                if (hasLineBelow) drawLine(lineColor, Offset(0f, size.height), Offset(size.width, size.height), strokeWidth = 1.dp.toPx())
            }
            .widthIn(max = CellMaxWidth)
            .padding(CellPadding),
    )
}

@Preview
@Composable
private fun GradeTableCellPreview() = AppTheme(darkTheme = false) {
    Surface { GradeTableCell(cell = TableCell.Number("87.7"), isHeader = false, hasLineBelow = true) }
}
