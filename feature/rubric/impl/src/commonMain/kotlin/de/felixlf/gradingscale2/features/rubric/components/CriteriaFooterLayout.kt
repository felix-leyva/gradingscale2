package de.felixlf.gradingscale2.features.rubric.components

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.theme.AppTheme
import kotlin.math.max

private val HORIZONTAL_GAP = 8.dp
private val VERTICAL_GAP = 4.dp

/**
 * Places [leading] on the start and [trailing] on the end, wrapping [trailing] right-aligned onto
 * a second line when horizontal space is tight, and vertically centering single-line content.
 */
@Composable
internal fun CriteriaFooterLayout(
    minHeight: Dp,
    leading: @Composable () -> Unit,
    trailing: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    Layout(
        modifier = modifier,
        contents = listOf(leading, trailing),
    ) { (leadingMeasurables, trailingMeasurables), constraints ->
        val hGapPx = HORIZONTAL_GAP.roundToPx()
        val vGapPx = VERTICAL_GAP.roundToPx()
        val minHeightPx = minHeight.roundToPx()

        val looseConstraints = constraints.copy(minWidth = 0, minHeight = 0)
        val leadingPlaceable = leadingMeasurables.single().measure(looseConstraints)
        val trailingPlaceable = trailingMeasurables.single().measure(looseConstraints)

        val fitsSingleLine = constraints.maxWidth == Constraints.Infinity ||
            leadingPlaceable.width + hGapPx + trailingPlaceable.width <= constraints.maxWidth

        if (fitsSingleLine) {
            measureSingleLineFooter(constraints, leadingPlaceable, trailingPlaceable, minHeightPx, hGapPx)
        } else {
            measureWrappedFooter(constraints, leadingPlaceable, trailingPlaceable, minHeightPx, vGapPx)
        }
    }
}

private fun MeasureScope.measureSingleLineFooter(
    constraints: Constraints,
    leadingPlaceable: Placeable,
    trailingPlaceable: Placeable,
    minHeightPx: Int,
    hGapPx: Int,
): MeasureResult {
    val maxWidth = constraints.maxWidth
    val layoutWidth = constraints.constrainWidth(
        if (maxWidth == Constraints.Infinity) {
            leadingPlaceable.width + hGapPx + trailingPlaceable.width
        } else {
            maxWidth
        },
    )
    val rowHeight = constraints.constrainHeight(
        max(minHeightPx, max(leadingPlaceable.height, trailingPlaceable.height)),
    )
    return layout(layoutWidth, rowHeight) {
        leadingPlaceable.placeRelative(x = 0, y = (rowHeight - leadingPlaceable.height) / 2)
        trailingPlaceable.placeRelative(
            x = (layoutWidth - trailingPlaceable.width).coerceAtLeast(0),
            y = (rowHeight - trailingPlaceable.height) / 2,
        )
    }
}

private fun MeasureScope.measureWrappedFooter(
    constraints: Constraints,
    leadingPlaceable: Placeable,
    trailingPlaceable: Placeable,
    minHeightPx: Int,
    vGapPx: Int,
): MeasureResult {
    val layoutWidth = constraints.constrainWidth(constraints.maxWidth)
    val totalHeight = constraints.constrainHeight(
        max(minHeightPx, leadingPlaceable.height + vGapPx + trailingPlaceable.height),
    )
    return layout(layoutWidth, totalHeight) {
        leadingPlaceable.placeRelative(x = 0, y = 0)
        trailingPlaceable.placeRelative(
            x = (layoutWidth - trailingPlaceable.width).coerceAtLeast(0),
            y = leadingPlaceable.height + vGapPx,
        )
    }
}

@Preview
@Composable
private fun CriteriaFooterLayoutSingleLineLightPreview() = AppTheme(darkTheme = false) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
        CriteriaFooterLayout(
            minHeight = 48.dp,
            leading = { Text(text = "+ Add criterion") },
            trailing = { Text(text = "Total 100%") },
            modifier = Modifier.width(360.dp).padding(8.dp),
        )
    }
}

@Preview
@Composable
private fun CriteriaFooterLayoutWrappedDarkPreview() = AppTheme(darkTheme = true) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
        CriteriaFooterLayout(
            minHeight = 48.dp,
            leading = { Text(text = "+ Add main criterion") },
            trailing = { Text(text = "Total 100%  [Pie]") },
            modifier = Modifier.width(220.dp).padding(8.dp),
        )
    }
}
