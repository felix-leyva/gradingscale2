package de.felixlf.gradingscale2.features.rubric.grading.desktop

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradeStudentCommand
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradingGrid
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradingGridHeader
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradingGridRow
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.rubricColors
import de.felixlf.gradingscale2.uicomponents.uitext.nameOrMissing
import kotlinx.collections.immutable.ImmutableList

/**
 * A leaf row (criteria in rows) or a level row (swapped): the sticky header and one cell per column, all stretched to
 * the tallest cell so dividers and the sticky background line up. [columns] name the leaf of a swapped cell.
 */
@Composable
internal fun GradingGridCellsRow(
    row: GradingGridRow.Cells,
    columns: ImmutableList<GradingGridHeader>,
    scroll: ScrollState,
    onCommand: (GradeStudentCommand) -> Unit,
    modifier: Modifier = Modifier,
) {
    val divider = MaterialTheme.colorScheme.outlineVariant
    Row(modifier = modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
        GradingGridHeaderCell(
            header = row.header,
            isColumn = false,
            onCommand = onCommand,
            modifier = Modifier
                .width(GradingGridMetrics.FIRST_COLUMN_WIDTH)
                .fillMaxHeight()
                .gridStickyCell(scroll, MaterialTheme.rubricColors.raisedCard),
        )
        row.cells.forEachIndexed { index, cell ->
            key(cell.key) {
                GradingGridCellButton(
                    cell = cell,
                    criterionName = nameOrMissing(leafName(row.header, columns.getOrNull(index))),
                    onCommand = onCommand,
                    modifier = Modifier.weight(1f).fillMaxHeight().gridCellStartBorder(divider),
                )
            }
        }
    }
}

/** The leaf a cell grades: the row header with criteria in rows, the column header when swapped. */
private fun leafName(rowHeader: GradingGridHeader, column: GradingGridHeader?): String =
    ((rowHeader as? GradingGridHeader.Leaf) ?: (column as? GradingGridHeader.Leaf))?.name.orEmpty()

@Composable
private fun GradingGridCellsRowsPreview(darkTheme: Boolean) = AppTheme(darkTheme = darkTheme) {
    Column(Modifier.width(1390.dp)) {
        PreviewRow(GradingDesktopPreviewData.germanGrid, rowIndex = 0)
        PreviewRow(GradingDesktopPreviewData.lenaGrid, rowIndex = 3)
        PreviewRow(GradingDesktopPreviewData.swappedGrid, rowIndex = 1)
    }
}

/** Leaf row with a selected cell (Anna Range), ungraded leaf row (Lena Conjugation), swapped level row (grade 2). */
@Composable
private fun PreviewRow(grid: GradingGrid, rowIndex: Int) {
    val row = grid.rows.filterIsInstance<GradingGridRow.Cells>()[rowIndex]
    GradingGridCellsRow(row = row, columns = grid.columns, scroll = rememberScrollState(), onCommand = {})
    HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
}

@Preview(widthDp = 1390)
@Composable
private fun GradingGridCellsRowLightPreview() = GradingGridCellsRowsPreview(darkTheme = false)

@Preview(widthDp = 1390)
@Composable
private fun GradingGridCellsRowDarkPreview() = GradingGridCellsRowsPreview(darkTheme = true)
