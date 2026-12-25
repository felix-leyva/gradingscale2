package de.felixlf.gradingscale2.features.rubric.components.share

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.entities.rubric.GradeShareBreakdown
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.rubricColors

private val GAP_WIDTH = 2.dp

// The label's box inside the round hole. Its corners must stay inside the circle: width² + height² < 1.
private const val CENTER_LABEL_WIDTH_FRACTION = 0.78f
private const val CENTER_LABEL_HEIGHT_FRACTION = 0.58f

/**
 * Two-ring share pie: mains inside, sub-criteria outside tinted from their parent (spec §5.3).
 * [gapColor] must equal the container background (sheet: surfaceContainerLow, dialog: surfaceContainerHigh,
 * inline: the host card), otherwise the separators read as visible lines, especially in dark mode (OQ-5).
 */
@Composable
internal fun GradeSharePieChart(
    breakdown: GradeShareBreakdown,
    selection: GradeShareSelection,
    gapColor: Color,
    modifier: Modifier = Modifier,
    chartSize: Dp = 200.dp,
    onSliceClick: (sliceId: String?) -> Unit = {},
) {
    val rubricColors = MaterialTheme.rubricColors
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val summary = gradeShareAccessibleSummary(breakdown)
    // The gesture coroutine is keyed on Unit so it never restarts mid-gesture, yet it must call the latest
    // callback (which closes over the current selection) and hit-test the latest breakdown.
    val currentOnSliceClick by rememberUpdatedState(onSliceClick)
    val currentBreakdown by rememberUpdatedState(breakdown)
    val holeDiameter = chartSize * GradeShareRings.HOLE_FRACTION

    Box(modifier = modifier.size(chartSize), contentAlignment = Alignment.Center) {
        Canvas(
            modifier = Modifier
                .matchParentSize()
                .semantics { contentDescription = summary }
                .pointerInput(Unit) {
                    detectTapGestures { tap ->
                        val rings = GradeShareRings.forOuterRadius(minOf(size.width, size.height) / 2f)
                        val sliceId = GradeShareHitTester.hitTest(
                            breakdown = currentBreakdown,
                            rings = rings,
                            dx = tap.x - size.width / 2f,
                            dy = tap.y - size.height / 2f,
                        )
                        currentOnSliceClick(sliceId)
                    }
                },
        ) {
            drawGradeShareRings(breakdown, selection, rubricColors, trackColor, gapColor, gapWidth = GAP_WIDTH.toPx())
        }
        GradeShareCenterLabel(
            breakdown = breakdown,
            selection = selection,
            modifier = Modifier.size(holeDiameter * CENTER_LABEL_WIDTH_FRACTION, holeDiameter * CENTER_LABEL_HEIGHT_FRACTION),
        )
    }
}

@Composable
private fun GradeSharePieChartPreview(
    darkTheme: Boolean,
    breakdown: GradeShareBreakdown = GradeSharePreviewData.oralExam,
    selectedId: String? = null,
    chartSize: Dp = 200.dp,
) = AppTheme(darkTheme = darkTheme) {
    val background = MaterialTheme.colorScheme.surfaceContainerLow
    Surface(color = background) {
        GradeSharePieChart(
            breakdown = breakdown,
            selection = GradeShareSelection.resolve(breakdown, selectedId),
            gapColor = background,
            chartSize = chartSize,
        )
    }
}

@Preview(name = "Pie Light")
@Composable
private fun GradeSharePieChartLightPreview() = GradeSharePieChartPreview(darkTheme = false)

@Preview(name = "Pie Dark")
@Composable
private fun GradeSharePieChartDarkPreview() = GradeSharePieChartPreview(darkTheme = true)

@Preview(name = "Pie Selected Main")
@Composable
private fun GradeSharePieChartSelectedMainPreview() = GradeSharePieChartPreview(darkTheme = false, selectedId = "grammar")

@Preview(name = "Pie Selected Sub Dark")
@Composable
private fun GradeSharePieChartSelectedSubPreview() = GradeSharePieChartPreview(darkTheme = true, selectedId = "range")

@Preview(name = "Pie Single Graded Directly")
@Composable
private fun GradeSharePieChartGradedDirectlyPreview() =
    GradeSharePieChartPreview(darkTheme = false, breakdown = GradeSharePreviewData.singleGradedDirectly)

@Preview(name = "Pie All Zero Weights")
@Composable
private fun GradeSharePieChartAllZeroPreview() = GradeSharePieChartPreview(darkTheme = false, breakdown = GradeSharePreviewData.allZero)

@Preview(name = "Pie Smallest")
@Composable
private fun GradeSharePieChartSmallestPreview() = GradeSharePieChartPreview(darkTheme = false, chartSize = 160.dp)

@Preview(name = "Pie Smallest Selected Huge Font Dark", fontScale = 2f)
@Composable
private fun GradeSharePieChartSmallestHugeFontPreview() =
    GradeSharePieChartPreview(darkTheme = true, selectedId = "structure", chartSize = 160.dp)
