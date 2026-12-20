package de.felixlf.gradingscale2.features.rubric.grading.desktop

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradeStudentCommand
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradingGrid
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradingGridRow
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.rubricColors

private val FRAME_SHAPE = RoundedCornerShape(12.dp)

/**
 * The bordered grid (boards 06 / 08 / 38): one horizontalScroll for all rows; the content is at least the board's
 * `190 + 148·n` wide and fills wider viewports, so many levels scroll sideways under a sticky first column. Rows sit in
 * a plain Column (bounded), the page is the vertical scroller; scrolling never recomposes (layout / draw reads only).
 */
@Composable
internal fun GradingGridTable(
    grid: GradingGrid,
    onCommand: (GradeStudentCommand) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scroll = rememberScrollState()
    val divider = MaterialTheme.colorScheme.outlineVariant
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(FRAME_SHAPE)
            .background(MaterialTheme.rubricColors.raisedCard)
            .border(width = 1.dp, color = divider, shape = FRAME_SHAPE)
            .horizontalScroll(scroll),
        propagateMinConstraints = true,
    ) {
        Column(modifier = Modifier.atLeastWidth(GradingGridMetrics.minContentWidth(grid.columns.size))) {
            GradingGridHeaderRow(grid = grid, scroll = scroll, onCommand = onCommand)
            grid.rows.forEach { row ->
                key(row.key) {
                    HorizontalDivider(thickness = 1.dp, color = divider)
                    GridRow(row, grid, scroll, onCommand)
                }
            }
        }
    }
}

@Composable
private fun GridRow(row: GradingGridRow, grid: GradingGrid, scroll: ScrollState, onCommand: (GradeStudentCommand) -> Unit) {
    when (row) {
        is GradingGridRow.Group -> GradingGridGroupRow(group = row, scroll = scroll)
        is GradingGridRow.Cells -> GradingGridCellsRow(row = row, columns = grid.columns, scroll = scroll, onCommand = onCommand)
    }
}

@Composable
private fun GradingGridTablePreview(darkTheme: Boolean, grid: GradingGrid) = AppTheme(darkTheme = darkTheme) {
    Column(
        modifier = Modifier.background(MaterialTheme.colorScheme.background).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (grid.isManyColumns) ManyColumnsHint(grid)
        GradingGridTable(grid = grid, onCommand = {})
    }
}

@Preview(widthDp = 1440, heightDp = 1040)
@Composable
private fun GradingGridTableGermanPreview() = GradingGridTablePreview(darkTheme = false, grid = GradingDesktopPreviewData.germanGrid)

@Preview(widthDp = 1440, heightDp = 1040)
@Composable
private fun GradingGridTableGermanDarkPreview() = GradingGridTablePreview(darkTheme = true, grid = GradingDesktopPreviewData.germanGrid)

@Preview(widthDp = 1440, heightDp = 900)
@Composable
private fun GradingGridTableSwappedPreview() = GradingGridTablePreview(darkTheme = false, grid = GradingDesktopPreviewData.swappedGrid)

@Preview(widthDp = 1440, heightDp = 1040)
@Composable
private fun GradingGridTableKmkPreview() = GradingGridTablePreview(darkTheme = false, grid = GradingDesktopPreviewData.kmkGrid)

@Preview(widthDp = 1440, heightDp = 1040)
@Composable
private fun GradingGridTableKmkDarkPreview() = GradingGridTablePreview(darkTheme = true, grid = GradingDesktopPreviewData.kmkGrid)

@Preview(widthDp = 1200, heightDp = 1040)
@Composable
private fun GradingGridTableCustomLevelsPreview() = GradingGridTablePreview(darkTheme = false, grid = GradingDesktopPreviewData.customGrid)

@Preview(widthDp = 1440, heightDp = 1200, fontScale = 1.3f)
@Composable
private fun GradingGridTableLargeFontPreview() = GradingGridTablePreview(darkTheme = false, grid = GradingDesktopPreviewData.germanGrid)
