package de.felixlf.gradingscale2.scaffold

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRailDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.surfaceColorAtElevation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.round
import androidx.compose.ui.unit.toIntRect
import de.felixlf.gradingscale2.navigation.Destinations
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.stringResource

private const val MAX_LABEL_FONT_SCALE = 1.3f
private val BorderWidth = 1.dp
private val LabelPadding = 2.dp
private val LabelledItemSpacing = 4.dp

/**
 * The side navigation. Its own and not Material's, because that one grows with its labels (132 dp, at 200 % text
 * 263 dp) and the content must know its width: this rail is exactly [NavigationLayout.railWidth] wide, border included.
 * It scrolls when the window is too low, and the selected item is always scrolled into view.
 */
@Composable
internal fun AppNavigationRail(
    layout: NavigationLayout,
    selected: Destinations?,
    onSelect: (Destinations) -> Unit,
    containerColor: Color,
    colors: CompactNavigationBarColors,
    modifier: Modifier = Modifier,
) {
    val railWidth = layout.railWidth ?: return
    val itemWidth = railWidth - BorderWidth
    val insets = NavigationRailDefaults.windowInsets
    Surface(color = containerColor, modifier = modifier.fillMaxHeight()) {
        Row(modifier = Modifier.windowInsetsPadding(insets.only(WindowInsetsSides.Start)).width(railWidth)) {
            WithCappedFontScale {
                RailItems(
                    labelStyle = if (layout.showsRailLabels) railLabelStyle(itemWidth - LabelPadding * 2) else null,
                    selected = selected,
                    onSelect = onSelect,
                    colors = colors,
                    modifier = Modifier.width(itemWidth).windowInsetsPadding(insets.only(WindowInsetsSides.Vertical)),
                )
            }
            VerticalDivider(thickness = BorderWidth, color = MaterialTheme.colorScheme.outlineVariant)
        }
    }
}

/** Larger labels would not fit the fixed width. The spoken names do not depend on it. */
@Composable
private fun WithCappedFontScale(content: @Composable () -> Unit) {
    val density = LocalDensity.current
    val capped = Density(density = density.density, fontScale = density.fontScale.coerceAtMost(MAX_LABEL_FONT_SCALE))
    CompositionLocalProvider(LocalDensity provides capped, content = content)
}

/** One size for all labels: the widest word of all of them decides, so no word breaks and no item stands out. */
@Composable
private fun railLabelStyle(maxWidth: Dp): TextStyle? {
    val allLabels = Destinations.entries.map { stringResource(it.label) }.joinToString(separator = " ")
    return fittedLabelStyle(allLabels, MaterialTheme.typography.labelMedium, maxWidth)
}

@Composable
private fun RailItems(
    labelStyle: TextStyle?,
    selected: Destinations?,
    onSelect: (Destinations) -> Unit,
    colors: CompactNavigationBarColors,
    modifier: Modifier = Modifier,
) {
    val scrollState = rememberScrollState()
    val itemBounds = remember { mutableStateMapOf<Destinations, IntRect>() }
    val selectedBounds = itemBounds[selected]
    LaunchedEffect(selectedBounds, scrollState.viewportSize) {
        if (selectedBounds == null || scrollState.viewportSize == 0) return@LaunchedEffect
        // Without animation: animations started by a window resize freeze the desktop app.
        scrollState.scrollTo(
            scrollToShow(
                itemTop = selectedBounds.top,
                itemBottom = selectedBounds.bottom,
                viewportHeight = scrollState.viewportSize,
                current = scrollState.value,
            ),
        )
    }
    Column(
        modifier = modifier.fillMaxHeight().verticalScroll(scrollState).selectableGroup(),
        verticalArrangement = Arrangement.spacedBy(if (labelStyle == null) 0.dp else LabelledItemSpacing),
    ) {
        Destinations.entries.forEach { destination ->
            AppNavigationRailItem(
                destination = destination,
                isSelected = destination == selected,
                labelStyle = labelStyle,
                onClick = { onSelect(destination) },
                colors = colors,
                modifier = Modifier
                    .fillMaxWidth()
                    // Not boundsInParent: those are empty for an item that is scrolled out.
                    .onPlaced { itemBounds[destination] = it.size.toIntRect().translate(it.positionInParent().round()) },
            )
        }
    }
}

/** The smallest scroll that shows the whole item; an item higher than the viewport starts at its top. */
internal fun scrollToShow(itemTop: Int, itemBottom: Int, viewportHeight: Int, current: Int): Int = when {
    itemBottom - itemTop >= viewportHeight || itemTop < current -> itemTop
    itemBottom > current + viewportHeight -> itemBottom - viewportHeight
    else -> current
}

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
    AppNavigationRailPreview(NavigationLayout.IconRail, darkTheme = true, selected = Destinations.Classes)

@Preview(heightDp = 312)
@Composable
private fun LowRailLightPreview() =
    AppNavigationRailPreview(NavigationLayout.LowRail, darkTheme = false, selected = Destinations.Rubrics)
