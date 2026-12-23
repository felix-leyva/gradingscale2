package de.felixlf.gradingscale2.features.rubric.grading

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp

/**
 * [label] at the start and percent, [grade] and icon at the end, on one line if everything fits, else on two. Only the
 * grade is ever narrowed, to [minGradeWidth] before a second line is used: a low window has no height for the long name
 * of an own grade, but a usual grade must not be cut there either.
 */
@Composable
internal fun CompactResultLayout(
    label: @Composable () -> Unit,
    percent: @Composable () -> Unit,
    grade: @Composable () -> Unit,
    icon: @Composable () -> Unit,
    minGradeWidth: Dp,
    spacing: Dp,
    modifier: Modifier = Modifier,
) = Layout(contents = listOf(label, percent, grade, icon), modifier = modifier) { slots, constraints ->
    val (labelText, percentText, gradeText, chevron) = slots.map { it.single() }
    val width = constraints.maxWidth
    val gap = spacing.roundToPx()
    val loose = Constraints(maxWidth = width)
    val labelPlaceable = labelText.measure(loose)
    val iconPlaceable = chevron.measure(loose)
    val percentPlaceable = percentText.measure(loose)
    val besideGrade = percentPlaceable.width + iconPlaceable.width + 2 * gap
    val neededForGrade = minOf(gradeText.maxIntrinsicWidth(Constraints.Infinity), minGradeWidth.roundToPx())
    val isSingleLine = labelPlaceable.width + gap + besideGrade + neededForGrade <= width
    val usedByLabel = if (isSingleLine) labelPlaceable.width + gap else 0
    val gradePlaceable = gradeText.measure(Constraints(maxWidth = (width - usedByLabel - besideGrade).coerceAtLeast(0)))

    val values = listOf(percentPlaceable, gradePlaceable, iconPlaceable)
    val valuesHeight = values.maxOf { it.height }
    val contentHeight = if (isSingleLine) maxOf(labelPlaceable.height, valuesHeight) else labelPlaceable.height + valuesHeight
    val height = contentHeight.coerceIn(constraints.minHeight, constraints.maxHeight)
    layout(width, height) {
        val top = (height - contentHeight) / 2
        val valuesTop = if (isSingleLine) top else top + labelPlaceable.height
        val lineHeight = if (isSingleLine) contentHeight else valuesHeight
        val center = { placeable: Placeable, space: Int -> (space - placeable.height) / 2 }
        labelPlaceable.placeRelative(0, if (isSingleLine) top + center(labelPlaceable, lineHeight) else top)
        // From start to end, because a screen reader reads the texts of the bar in the order they are placed.
        val valuesStart = width - values.sumOf { it.width } - 2 * gap
        values.fold(valuesStart) { start, placeable ->
            placeable.placeRelative(start, valuesTop + center(placeable, lineHeight))
            start + placeable.width + gap
        }
    }
}
