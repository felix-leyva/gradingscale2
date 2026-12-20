package de.felixlf.gradingscale2.features.rubric.grading.desktop

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_desktop_corner_criteria_rows
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_desktop_corner_levels_rows
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradeStudentCommand
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradingGrid
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.stringResource

/**
 * The grid's header row on surfaceContainer: the sticky corner ("CRITERION / LEVEL", swapped "LEVEL / CRITERION",
 * bottom-aligned) and one header per column, all stretched to the tallest so the column dividers run through.
 */
@Composable
internal fun GradingGridHeaderRow(
    grid: GradingGrid,
    scroll: ScrollState,
    onCommand: (GradeStudentCommand) -> Unit,
    modifier: Modifier = Modifier,
) {
    val background = MaterialTheme.colorScheme.surfaceContainer
    val divider = MaterialTheme.colorScheme.outlineVariant
    Row(modifier = modifier.fillMaxWidth().height(IntrinsicSize.Min).background(background)) {
        Box(
            modifier = Modifier
                .width(GradingGridMetrics.FIRST_COLUMN_WIDTH)
                .fillMaxHeight()
                .gridStickyCell(scroll, background)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            contentAlignment = Alignment.BottomStart,
        ) {
            Text(
                text = stringResource(
                    if (grid.axesSwapped) {
                        Res.string.rubric_grading_desktop_corner_levels_rows
                    } else {
                        Res.string.rubric_grading_desktop_corner_criteria_rows
                    },
                ),
                style = desktopLabelStyle(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        grid.columns.forEach { column ->
            key(column.key) {
                GradingGridHeaderCell(
                    header = column,
                    isColumn = true,
                    onCommand = onCommand,
                    modifier = Modifier.weight(1f).fillMaxHeight().gridCellStartBorder(divider),
                )
            }
        }
    }
}

@Composable
private fun GradingGridHeaderRowsPreview(darkTheme: Boolean) = AppTheme(darkTheme = darkTheme) {
    Column {
        listOf(GradingDesktopPreviewData.germanGrid, GradingDesktopPreviewData.swappedGrid).forEach { grid ->
            GradingGridHeaderRow(grid = grid, scroll = rememberScrollState(), onCommand = {})
        }
        val scroll = rememberScrollState()
        Box(Modifier.horizontalScroll(scroll)) {
            GradingGridHeaderRow(
                grid = GradingDesktopPreviewData.kmkGrid,
                scroll = scroll,
                onCommand = {},
                modifier = Modifier.width(GradingGridMetrics.minContentWidth(GradingDesktopPreviewData.kmkGrid.columns.size)),
            )
        }
    }
}

@Preview(widthDp = 1390)
@Composable
private fun GradingGridHeaderRowLightPreview() = GradingGridHeaderRowsPreview(darkTheme = false)

@Preview(widthDp = 1390)
@Composable
private fun GradingGridHeaderRowDarkPreview() = GradingGridHeaderRowsPreview(darkTheme = true)
