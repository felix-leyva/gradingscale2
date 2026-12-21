package de.felixlf.gradingscale2.features.rubric.components.levels

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import de.felixlf.gradingscale2.uicomponents.rubric.fontScaledSize

private val NAME_MIN_WIDTH = 110.dp
private val HORIZONTAL_GAP = 8.dp
private val WRAP_GAP = 6.dp

/**
 * The design's flex-wrap row: badge, name field (flexible, at least 110 dp) and the trailing "starts at" group. When
 * the trailing group no longer fits next to a 110 dp name (scaled with the font), it moves to its own line,
 * aligned to the end, and the name takes the full width next to the badge.
 */
@Composable
internal fun CustomLevelRowLayout(
    badge: @Composable () -> Unit,
    name: @Composable () -> Unit,
    trailing: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    nameMinWidth: Dp = fontScaledSize(NAME_MIN_WIDTH),
) {
    Layout(
        contents = listOf(badge, name, trailing),
        modifier = modifier,
    ) { (badgeMeasurables, nameMeasurables, trailingMeasurables), constraints ->
        val gap = HORIZONTAL_GAP.roundToPx()
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val badgePlaceable = badgeMeasurables.first().measure(loose)
        val trailingPlaceable = trailingMeasurables.first().measure(loose)
        val width = constraints.maxWidth
        val nameSpaceInline = width - badgePlaceable.width - trailingPlaceable.width - 2 * gap
        val wraps = nameSpaceInline < nameMinWidth.roundToPx()
        val nameWidth = (if (wraps) width - badgePlaceable.width - gap else nameSpaceInline).coerceAtLeast(0)
        val namePlaceable = nameMeasurables.first().measure(Constraints.fixedWidth(nameWidth))
        val firstLineHeight = maxOf(badgePlaceable.height, namePlaceable.height, if (wraps) 0 else trailingPlaceable.height)
        val wrapGap = WRAP_GAP.roundToPx()
        val height = if (wraps) firstLineHeight + wrapGap + trailingPlaceable.height else firstLineHeight
        layout(width, height) {
            badgePlaceable.placeRelative(0, (firstLineHeight - badgePlaceable.height) / 2)
            namePlaceable.placeRelative(badgePlaceable.width + gap, (firstLineHeight - namePlaceable.height) / 2)
            if (wraps) {
                trailingPlaceable.placeRelative(width - trailingPlaceable.width, firstLineHeight + wrapGap)
            } else {
                trailingPlaceable.placeRelative(width - trailingPlaceable.width, (firstLineHeight - trailingPlaceable.height) / 2)
            }
        }
    }
}

/** Placeholder blocks: the first row keeps the trailing group inline, the second wraps it under the name. */
@Composable
private fun CustomLevelRowLayoutPreview(darkTheme: Boolean) = AppTheme(darkTheme = darkTheme) {
    val colorScheme = MaterialTheme.colorScheme
    Surface(color = MaterialTheme.rubricColors.raisedCard) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            listOf("Inline" to 96.dp, "Wrapped" to 200.dp).forEach { (label, trailingWidth) ->
                CustomLevelRowLayout(
                    badge = { Box(Modifier.size(36.dp).background(colorScheme.primaryContainer)) },
                    name = {
                        Box(
                            Modifier.fillMaxWidth().height(44.dp).background(colorScheme.surfaceContainerHighest),
                        ) { Text(label, color = colorScheme.onSurface) }
                    },
                    trailing = { Box(Modifier.width(trailingWidth).height(44.dp).background(colorScheme.secondaryContainer)) },
                )
            }
        }
    }
}

@Preview(widthDp = 320)
@Composable
private fun CustomLevelRowLayoutLightPreview() = CustomLevelRowLayoutPreview(darkTheme = false)

@Preview(widthDp = 320)
@Composable
private fun CustomLevelRowLayoutDarkPreview() = CustomLevelRowLayoutPreview(darkTheme = true)
