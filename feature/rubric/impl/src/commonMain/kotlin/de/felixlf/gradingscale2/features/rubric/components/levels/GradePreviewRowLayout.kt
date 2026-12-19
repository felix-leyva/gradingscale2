package de.felixlf.gradingscale2.features.rubric.components.levels

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.rubricColors

private val GRADE_MIN_WIDTH = 72.dp
private val COLUMN_GAP = 8.dp
private const val GRADE_SHARE = 0.4f

/**
 * One row (or the header) of the grade preview table. Widths depend only on the panel width and [rangeWidth], so
 * every row and the header line up: RANGE is [rangeWidth] (the widest range, measured once), GRADE takes 40 % of the
 * rest but at least 72 dp, LEVEL gets the remainder. Cells are vertically centred.
 */
@Composable
internal fun GradePreviewRowLayout(
    rangeWidth: Dp,
    grade: @Composable () -> Unit,
    range: @Composable () -> Unit,
    level: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    Layout(
        contents = listOf(grade, range, level),
        modifier = modifier,
    ) { (gradeMeasurables, rangeMeasurables, levelMeasurables), constraints ->
        val gap = COLUMN_GAP.roundToPx()
        val width = constraints.maxWidth
        val rangePx = rangeWidth.roundToPx().coerceAtMost(width)
        val available = (width - rangePx - 2 * gap).coerceAtLeast(0)
        val gradePx = maxOf(GRADE_MIN_WIDTH.roundToPx(), (available * GRADE_SHARE).toInt()).coerceAtMost(available)
        val levelPx = available - gradePx
        val gradePlaceable = gradeMeasurables.first().measure(Constraints.fixedWidth(gradePx))
        val rangePlaceable = rangeMeasurables.first().measure(Constraints.fixedWidth(rangePx))
        val levelPlaceable = levelMeasurables.first().measure(Constraints.fixedWidth(levelPx))
        val height = maxOf(gradePlaceable.height, rangePlaceable.height, levelPlaceable.height, constraints.minHeight)
        layout(width, height) {
            gradePlaceable.placeRelative(0, (height - gradePlaceable.height) / 2)
            rangePlaceable.placeRelative(gradePx + gap, (height - rangePlaceable.height) / 2)
            levelPlaceable.placeRelative(gradePx + rangePx + 2 * gap, (height - levelPlaceable.height) / 2)
        }
    }
}

@Composable
private fun GradePreviewRowLayoutPreview(darkTheme: Boolean) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.rubricColors.raisedCard) {
        Column(modifier = Modifier.width(320.dp).padding(8.dp)) {
            listOf("10 - IV (Sobresaliente)" to "100–100%", "1" to "92–100%").forEach { (gradeName, rangeText) ->
                GradePreviewRowLayout(
                    rangeWidth = 72.dp,
                    grade = { Text(gradeName, maxLines = 2) },
                    range = { Text(rangeText, softWrap = false) },
                    level = { Text("Excellent") },
                )
            }
        }
    }
}

@Preview(widthDp = 320)
@Composable
private fun GradePreviewRowLayoutLightPreview() = GradePreviewRowLayoutPreview(darkTheme = false)

@Preview(widthDp = 320)
@Composable
private fun GradePreviewRowLayoutDarkPreview() = GradePreviewRowLayoutPreview(darkTheme = true)
