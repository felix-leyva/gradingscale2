package de.felixlf.gradingscale2.features.gradeexport

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.CollectionInfo
import androidx.compose.ui.semantics.CollectionItemInfo
import androidx.compose.ui.semantics.collectionInfo
import androidx.compose.ui.semantics.collectionItemInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.entities.features.export.SheetTable
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.adaptive.currentWindowHeight

/** At most this share of the window: title and buttons stay in sight beside a long class. */
private const val MAX_WINDOW_SHARE = 0.4f

/**
 * The table as it will be saved, scrollable both ways. Columns are as wide as their widest text and share what is left.
 * The first one, which names the row, stays in sight while the others scroll sideways.
 */
@Composable
internal fun GradeTablePreview(table: SheetTable, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(12.dp)
    val rows = remember(table) { listOf(table.header) + table.rows }
    val columnCount = table.header.size
    val sidewaysScroll = rememberScrollState()
    val edgeColor = MaterialTheme.colorScheme.outline
    Layout(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(max = currentWindowHeight() * MAX_WINDOW_SHARE)
            .clip(shape)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
            .verticalScroll(rememberScrollState())
            .horizontalScroll(sidewaysScroll)
            .semantics { collectionInfo = CollectionInfo(rowCount = rows.size, columnCount = columnCount) },
        content = {
            rows.forEachIndexed { rowIndex, row ->
                row.forEachIndexed { columnIndex, cell ->
                    val position = Modifier.semantics {
                        collectionItemInfo = CollectionItemInfo(rowIndex, rowSpan = 1, columnIndex = columnIndex, columnSpan = 1)
                    }
                    GradeTableCell(
                        cell = cell,
                        isHeader = rowIndex == 0,
                        hasLineBelow = rowIndex < rows.lastIndex,
                        wraps = columnIndex == 0,
                        modifier = if (columnIndex == 0) position.pinnedEdge(sidewaysScroll, edgeColor) else position,
                    )
                }
            }
        },
    ) { cells, constraints ->
        val grid = cells.chunked(columnCount)
        val natural = List(columnCount) { column -> grid.maxOf { it[column].maxIntrinsicWidth(Constraints.Infinity) } }
        // So that the others can be seen beside it, the column which stays gets half of the view. It gets more where the others
        // leave more, and up to two thirds rather than breaking a word.
        val view = constraints.minWidth
        val longestWord = grid.maxOf { it.first().minIntrinsicWidth(Constraints.Infinity) }
        val firstMax = maxOf(view / 2, longestWord.coerceAtMost(view * 2 / 3), view - natural.drop(1).sum())
        val fitted = natural.mapIndexed { column, width -> if (column == 0) width.coerceAtMost(firstMax) else width }
        val extra = (view - fitted.sum()).coerceAtLeast(0) / columnCount
        val widths = fitted.map { it + extra }
        val placeables = grid.map { row ->
            val height = row.indices.maxOf { row[it].maxIntrinsicHeight(widths[it]) }
            row.mapIndexed { column, cell -> cell.measure(Constraints.fixed(widths[column], height)) }
        }
        // What the division leaves over must not show as a strip beside the last column.
        layout(widths.sum(), placeables.sumOf { it.first().height }) {
            var y = 0
            placeables.forEach { row ->
                var x = 0
                row.forEachIndexed { column, cell ->
                    // Read while placing: a scroll moves the cells without measuring them again.
                    if (column == 0) cell.placeRelative(sidewaysScroll.value, y, zIndex = 1f) else cell.placeRelative(x, y)
                    x += cell.width
                }
                y += row.first().height
            }
        }
    }
}

/** A line between the column which stays and the ones which have moved below it. */
private fun Modifier.pinnedEdge(sidewaysScroll: ScrollState, color: Color): Modifier = drawWithContent {
    drawContent()
    if (sidewaysScroll.value == 0) return@drawWithContent
    val x = if (layoutDirection == LayoutDirection.Ltr) size.width else 0f
    drawLine(color, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1.dp.toPx())
}

@Preview(widthDp = 360)
@Composable
private fun GradeTablePreviewLightPreview() = AppTheme(darkTheme = false) {
    Surface { GradeTablePreview(GradeExportPreviewData.table) }
}

@Preview(widthDp = 700)
@Composable
private fun GradeTablePreviewWideDarkPreview() = AppTheme(darkTheme = true) {
    Surface { GradeTablePreview(GradeExportPreviewData.table) }
}
