package de.felixlf.gradingscale2.features.rubric.components

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Measurable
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

/**
 * Keeps [nameContent] at least [nameMinWidth] wide on a single row with [leading] and [controls],
 * wrapping [controls] right-aligned onto a second line when horizontal space is tight (spec §7.4, §11).
 */
@Composable
internal fun CriteriaRowLayout(
    nameMinWidth: Dp,
    minRowHeight: Dp,
    leading: @Composable () -> Unit,
    nameContent: @Composable () -> Unit,
    controls: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    horizontalGap: Dp = 4.dp,
    verticalGap: Dp = 6.dp,
) {
    Layout(
        modifier = modifier,
        contents = listOf(leading, nameContent, controls),
    ) { (leadingMeasurables, nameMeasurables, controlMeasurables), constraints ->
        val hGapPx = horizontalGap.roundToPx()
        val vGapPx = verticalGap.roundToPx()
        val nameMinPx = nameMinWidth.roundToPx()
        val minRowHeightPx = minRowHeight.roundToPx()

        val looseConstraints = constraints.copy(minWidth = 0, minHeight = 0)
        val leadingPlaceable = leadingMeasurables.single().measure(looseConstraints)
        val controlsPlaceable = controlMeasurables.single().measure(looseConstraints)

        val singleLineNameWidth = if (constraints.maxWidth == Constraints.Infinity) {
            Constraints.Infinity
        } else {
            constraints.maxWidth - leadingPlaceable.width - hGapPx - controlsPlaceable.width - hGapPx
        }

        if (singleLineNameWidth == Constraints.Infinity || singleLineNameWidth >= nameMinPx) {
            measureSingleLineRow(
                constraints = constraints,
                leadingPlaceable = leadingPlaceable,
                nameMeasurable = nameMeasurables.single(),
                controlsPlaceable = controlsPlaceable,
                singleLineNameWidth = singleLineNameWidth,
                nameMinPx = nameMinPx,
                minRowHeightPx = minRowHeightPx,
                hGapPx = hGapPx,
            )
        } else {
            measureWrappedRow(
                constraints = constraints,
                leadingPlaceable = leadingPlaceable,
                nameMeasurable = nameMeasurables.single(),
                controlsPlaceable = controlsPlaceable,
                minRowHeightPx = minRowHeightPx,
                hGapPx = hGapPx,
                vGapPx = vGapPx,
            )
        }
    }
}

private fun MeasureScope.measureSingleLineRow(
    constraints: Constraints,
    leadingPlaceable: Placeable,
    nameMeasurable: Measurable,
    controlsPlaceable: Placeable,
    singleLineNameWidth: Int,
    nameMinPx: Int,
    minRowHeightPx: Int,
    hGapPx: Int,
): MeasureResult {
    val maxWidth = constraints.maxWidth
    val nameConstraints = if (singleLineNameWidth == Constraints.Infinity) {
        constraints.copy(minWidth = nameMinPx, minHeight = 0)
    } else {
        Constraints(
            minWidth = singleLineNameWidth.coerceAtLeast(0),
            maxWidth = singleLineNameWidth.coerceAtLeast(0),
            minHeight = 0,
            maxHeight = constraints.maxHeight,
        )
    }
    val namePlaceable = nameMeasurable.measure(nameConstraints)
    val contentHeight = maxOf(leadingPlaceable.height, namePlaceable.height, controlsPlaceable.height)
    val rowHeight = constraints.constrainHeight(max(minRowHeightPx, contentHeight))
    val layoutWidth = constraints.constrainWidth(
        if (maxWidth == Constraints.Infinity) {
            leadingPlaceable.width + hGapPx + namePlaceable.width + hGapPx + controlsPlaceable.width
        } else {
            maxWidth
        },
    )

    return layout(layoutWidth, rowHeight) {
        leadingPlaceable.placeRelative(x = 0, y = (rowHeight - leadingPlaceable.height) / 2)
        val nameX = leadingPlaceable.width + hGapPx
        namePlaceable.placeRelative(x = nameX, y = (rowHeight - namePlaceable.height) / 2)
        val controlsX = if (maxWidth == Constraints.Infinity) {
            nameX + namePlaceable.width + hGapPx
        } else {
            (layoutWidth - controlsPlaceable.width).coerceAtLeast(0)
        }
        controlsPlaceable.placeRelative(x = controlsX, y = (rowHeight - controlsPlaceable.height) / 2)
    }
}

private fun MeasureScope.measureWrappedRow(
    constraints: Constraints,
    leadingPlaceable: Placeable,
    nameMeasurable: Measurable,
    controlsPlaceable: Placeable,
    minRowHeightPx: Int,
    hGapPx: Int,
    vGapPx: Int,
): MeasureResult {
    val layoutWidth = constraints.constrainWidth(constraints.maxWidth)
    val wrappedNameWidth = (layoutWidth - leadingPlaceable.width - hGapPx).coerceAtLeast(0)
    val namePlaceable = nameMeasurable.measure(
        Constraints(
            minWidth = wrappedNameWidth,
            maxWidth = wrappedNameWidth,
            minHeight = 0,
            maxHeight = constraints.maxHeight,
        ),
    )
    val firstLineHeight = maxOf(minRowHeightPx, leadingPlaceable.height, namePlaceable.height)
    val totalHeight = constraints.constrainHeight(firstLineHeight + vGapPx + controlsPlaceable.height)

    return layout(layoutWidth, totalHeight) {
        leadingPlaceable.placeRelative(x = 0, y = (firstLineHeight - leadingPlaceable.height) / 2)
        namePlaceable.placeRelative(
            x = leadingPlaceable.width + hGapPx,
            y = (firstLineHeight - namePlaceable.height) / 2,
        )
        controlsPlaceable.placeRelative(
            x = (layoutWidth - controlsPlaceable.width).coerceAtLeast(0),
            y = firstLineHeight + vGapPx,
        )
    }
}

@Preview
@Composable
private fun CriteriaRowLayoutSingleLineLightPreview() = AppTheme(darkTheme = false) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
        CriteriaRowLayout(
            nameMinWidth = 140.dp,
            minRowHeight = 44.dp,
            leading = { Text(text = "::", modifier = Modifier.padding(4.dp)) },
            nameContent = { Text(text = "Vocabulary and idiomatic range") },
            controls = { Text(text = "30%  [X]", modifier = Modifier.padding(4.dp)) },
            modifier = Modifier.width(360.dp).padding(8.dp),
        )
    }
}

@Preview
@Composable
private fun CriteriaRowLayoutWrappedDarkPreview() = AppTheme(darkTheme = true) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
        CriteriaRowLayout(
            nameMinWidth = 180.dp,
            minRowHeight = 44.dp,
            leading = { Text(text = "::", modifier = Modifier.padding(4.dp)) },
            nameContent = { Text(text = "Lexical variety and idiomatic expression") },
            controls = { Text(text = "30%  [X]", modifier = Modifier.padding(4.dp)) },
            modifier = Modifier.width(240.dp).padding(8.dp),
        )
    }
}
