package de.felixlf.gradingscale2.scaffold

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.surfaceColorAtElevation
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.navigation.Destinations
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.stringResource

private val PartsRailWidth = 60.dp

/**
 * The navigation of a window lower than 480 dp, a phone on its side: the main rail and beside it the parts of
 * "Rubrics & Classes", because eight items do not fit the height of one rail. Icons only, 120 dp together.
 */
@Composable
internal fun PhoneSideRails(
    selected: Destinations?,
    onSelect: (Destinations) -> Unit,
    containerColor: Color,
    colors: CompactNavigationBarColors,
    selectedPart: NavigationPart,
    onSelectPart: (NavigationPart) -> Unit,
    partsColors: PartsNavigationColors,
    modifier: Modifier = Modifier,
) {
    Row(modifier = modifier.fillMaxHeight()) {
        AppNavigationRail(
            layout = NavigationLayout.LowRail,
            selected = selected,
            onSelect = onSelect,
            containerColor = containerColor,
            colors = colors,
        )
        PartsSideRail(selected = selectedPart, onSelect = onSelectPart, colors = partsColors)
    }
}

/** Without a start inset: the main rail already stands between it and the window's edge. */
@Composable
private fun PartsSideRail(
    selected: NavigationPart,
    onSelect: (NavigationPart) -> Unit,
    colors: PartsNavigationColors,
) {
    RailSurface(
        width = PartsRailWidth,
        containerColor = colors.container,
        contentColor = colors.items.unselected,
        startInsets = WindowInsets(0),
    ) {
        ScrollingRailColumn(items = NavigationPart.entries, selected = selected, spacing = 0.dp) { part ->
            AppNavigationRailItem(
                icon = part.icon,
                label = stringResource(part.label),
                isSelected = part == selected,
                labelStyle = null,
                onClick = { onSelect(part) },
                colors = colors.items,
            )
        }
    }
}

@Composable
private fun PhoneSideRailsPreview(darkTheme: Boolean, isEditing: Boolean) = AppTheme(darkTheme = darkTheme) {
    PhoneSideRails(
        selected = Destinations.Rubrics,
        onSelect = {},
        containerColor = MaterialTheme.colorScheme.surfaceColorAtElevation(3.dp),
        colors = compactNavigationBarColors(),
        selectedPart = NavigationPart.Evaluations,
        onSelectPart = {},
        partsColors = if (isEditing) editingPartsColors() else neutralPartsColors(),
    )
}

@Preview(heightDp = 312)
@Composable
private fun PhoneSideRailsLightPreview() = PhoneSideRailsPreview(darkTheme = false, isEditing = false)

@Preview(heightDp = 312, fontScale = 2f)
@Composable
private fun PhoneSideRailsEditingDarkPreview() = PhoneSideRailsPreview(darkTheme = true, isEditing = true)
