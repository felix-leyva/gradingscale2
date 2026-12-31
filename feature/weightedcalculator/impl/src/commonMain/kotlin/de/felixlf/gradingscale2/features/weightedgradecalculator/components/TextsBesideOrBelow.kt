package de.felixlf.gradingscale2.features.weightedgradecalculator.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp

private val START_GAP = 10.dp
private val END_GAP = 4.dp
private val BELOW_GAP = 8.dp

/**
 * [start], [texts] and [end] in one row while every line of the texts fits there unbroken. Else the texts go below the two,
 * over the whole width: between them they had almost no room on phones with large text (#418). Like [BesideOrBelow] it
 * asks the texts how wide they are.
 */
@Composable
internal fun TextsBesideOrBelow(
    start: @Composable () -> Unit,
    texts: @Composable () -> Unit,
    end: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    Layout(contents = listOf(start, texts, end), modifier = modifier) { (startMeasurables, textMeasurables, endMeasurables), constraints ->
        val leading = startMeasurables.single().measure(Constraints())
        val trailing = endMeasurables.single().measure(Constraints())
        val measurable = textMeasurables.single()
        val width = constraints.maxWidth
        val textStart = leading.width + START_GAP.roundToPx()
        val widthBetween = width - textStart - END_GAP.roundToPx() - trailing.width
        val rowHeight = maxOf(leading.height, trailing.height)

        if (measurable.maxIntrinsicWidth(Constraints.Infinity) <= widthBetween) {
            val between = measurable.measure(Constraints.fixedWidth(widthBetween))
            val height = maxOf(rowHeight, between.height)
            layout(width, height) {
                leading.placeRelative(0, Alignment.CenterVertically.align(leading.height, height))
                between.placeRelative(textStart, Alignment.CenterVertically.align(between.height, height))
                trailing.placeRelative(width - trailing.width, Alignment.CenterVertically.align(trailing.height, height))
            }
        } else {
            val below = measurable.measure(Constraints.fixedWidth(width))
            val belowTop = rowHeight + BELOW_GAP.roundToPx()
            layout(width, belowTop + below.height) {
                leading.placeRelative(0, Alignment.CenterVertically.align(leading.height, rowHeight))
                trailing.placeRelative(width - trailing.width, Alignment.CenterVertically.align(trailing.height, rowHeight))
                below.placeRelative(0, belowTop)
            }
        }
    }
}
