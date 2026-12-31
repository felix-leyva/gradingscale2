package de.felixlf.gradingscale2.features.weightedgradecalculator.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints

/**
 * [actions] beside [title] while the longest word of the title fits next to them, else below it, at the end. Beside them
 * whatever the word, large text would leave the title a few letters of width (#416).
 */
@Composable
internal fun TitleWithActions(title: @Composable () -> Unit, actions: @Composable () -> Unit, modifier: Modifier = Modifier) {
    Layout(contents = listOf(title, actions), modifier = modifier) { (titleMeasurables, actionMeasurables), constraints ->
        val heading = titleMeasurables.single()
        val width = constraints.maxWidth
        val buttons = actionMeasurables.single().measure(constraints.copy(minWidth = 0, minHeight = 0))
        val widthBeside = width - buttons.width

        if (heading.minIntrinsicWidth(Constraints.Infinity) <= widthBeside) {
            val text = heading.measure(Constraints.fixedWidth(widthBeside))
            val height = maxOf(text.height, buttons.height)
            layout(width, height) {
                text.placeRelative(0, Alignment.CenterVertically.align(text.height, height))
                buttons.placeRelative(widthBeside, Alignment.CenterVertically.align(buttons.height, height))
            }
        } else {
            val text = heading.measure(Constraints.fixedWidth(width))
            layout(width, text.height + buttons.height) {
                text.placeRelative(0, 0)
                buttons.placeRelative(widthBeside, text.height)
            }
        }
    }
}
