package de.felixlf.gradingscale2.features.weightedgradecalculator.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp

/**
 * [content] beside [leading] while it fits there, else below it. It asks the content how wide it is, so no screen width or
 * text size has to be guessed.
 *
 * @param mayWrap true for a sentence, of which only the longest word has to fit; false for numbers, which keep their line.
 */
@Composable
internal fun BesideOrBelow(
    leading: @Composable () -> Unit,
    content: @Composable () -> Unit,
    gap: Dp,
    mayWrap: Boolean,
    modifier: Modifier = Modifier,
) {
    Layout(contents = listOf(leading, content), modifier = modifier) { (leadingMeasurables, contentMeasurables), constraints ->
        val start = leadingMeasurables.single().measure(Constraints())
        val measurable = contentMeasurables.single()
        val gapPx = gap.roundToPx()
        val width = constraints.maxWidth
        val widthBeside = width - start.width - gapPx
        val neededWidth = if (mayWrap) {
            measurable.minIntrinsicWidth(Constraints.Infinity)
        } else {
            measurable.maxIntrinsicWidth(Constraints.Infinity)
        }

        if (neededWidth <= widthBeside) {
            val end = measurable.measure(Constraints.fixedWidth(widthBeside))
            val height = maxOf(start.height, end.height)
            layout(width, height) {
                start.placeRelative(0, Alignment.CenterVertically.align(start.height, height))
                end.placeRelative(start.width + gapPx, Alignment.CenterVertically.align(end.height, height))
            }
        } else {
            val below = measurable.measure(Constraints.fixedWidth(width))
            layout(width, start.height + gapPx + below.height) {
                start.placeRelative((width - start.width) / 2, 0)
                below.placeRelative(0, start.height + gapPx)
            }
        }
    }
}
