package de.felixlf.gradingscale2.scaffold

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRailDefaults
import androidx.compose.material3.surfaceColorAtElevation
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.navigation.Destinations
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.fittedLabelStyle
import org.jetbrains.compose.resources.stringResource

private val LabelPadding = 2.dp
private val LabelledItemSpacing = 4.dp

/**
 * The side navigation. Its own and not Material's, because that one grows with its labels (132 dp, at 200 % text
 * 263 dp) and the content must know its width: this rail is exactly [NavigationLayout.railWidth] wide, border included.
 * It scrolls when the window is too low, and the selected item is always scrolled into view, together with what stands
 * [belowSelected] (the parts of "Rubrics & Classes", [RailPartsGroup]). [footer] stands below the tabs, is none of them
 * and never scrolls away.
 */
@Composable
internal fun AppNavigationRail(
    layout: NavigationLayout,
    selected: Destinations,
    onSelect: (Destinations) -> Unit,
    containerColor: Color,
    colors: CompactNavigationBarColors,
    modifier: Modifier = Modifier,
    belowSelected: @Composable () -> Unit = {},
    footer: (@Composable () -> Unit)? = null,
) {
    val railWidth = layout.railWidth ?: return
    RailSurface(
        width = railWidth,
        containerColor = containerColor,
        startInsets = NavigationRailDefaults.windowInsets.only(WindowInsetsSides.Start),
        modifier = modifier,
    ) {
        Column {
            CappedLabelScale {
                val labels = Destinations.entries.map { stringResource(it.label) }
                val labelStyle = if (layout.showsRailLabels) {
                    railLabelStyle(
                        labels,
                        maxWidth = railWidth - RailBorderWidth - LabelPadding * 2,
                    )
                } else {
                    null
                }
                ScrollingRailColumn(
                    items = Destinations.entries,
                    selected = selected,
                    spacing = railItemSpacing(labelStyle),
                    modifier = Modifier.weight(1f),
                ) { destination ->
                    AppNavigationRailItem(
                        icon = destination.icon,
                        label = stringResource(destination.label),
                        isSelected = destination == selected,
                        labelStyle = labelStyle,
                        onClick = { onSelect(destination) },
                        colors = colors,
                    )
                    if (destination == selected) belowSelected()
                }
            }
            footer?.invoke()
        }
    }
}

/** One size for all [labels]: the widest word of all of them decides, so no word breaks and no item stands out. */
@Composable
internal fun railLabelStyle(
    labels: List<String>,
    maxWidth: Dp,
    style: TextStyle = MaterialTheme.typography.labelMedium,
): TextStyle? = fittedLabelStyle(labels.joinToString(separator = " "), style, maxWidth)

internal fun railItemSpacing(labelStyle: TextStyle?): Dp = if (labelStyle == null) 0.dp else LabelledItemSpacing

@Composable
private fun AppNavigationRailPreview(layout: NavigationLayout, darkTheme: Boolean, selected: Destinations) =
    AppTheme(darkTheme = darkTheme) {
        AppNavigationRail(
            layout = layout,
            selected = selected,
            onSelect = {},
            containerColor = MaterialTheme.colorScheme.surfaceColorAtElevation(3.dp),
            colors = compactNavigationBarColors(),
        )
    }

@Preview(heightDp = 800)
@Composable
private fun LabelRailLightPreview() =
    AppNavigationRailPreview(NavigationLayout.LabelRail, darkTheme = false, selected = Destinations.WeightedGradeCalculator)

@Preview(heightDp = 640, fontScale = 2f)
@Composable
private fun LabelRailHugeFontDarkPreview() =
    AppNavigationRailPreview(NavigationLayout.LabelRail, darkTheme = true, selected = Destinations.GradeImporter)

@Preview(heightDp = 560)
@Composable
private fun IconRailDarkPreview() =
    AppNavigationRailPreview(NavigationLayout.IconRail, darkTheme = true, selected = Destinations.RubricsAndClasses)

@Preview(heightDp = 312)
@Composable
private fun LowRailLightPreview() =
    AppNavigationRailPreview(NavigationLayout.LowRail, darkTheme = false, selected = Destinations.RubricsAndClasses)
