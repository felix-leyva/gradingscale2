package de.felixlf.gradingscale2.scaffold

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.navigation.RubricPart
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.stringResource

/**
 * The parts of "Rubrics & Classes" in a rail of their own, beside [AppNavigationRail], on a phone on its side: eight items
 * do not fit the height of one rail. Icons only. [width] is [NavigationLayout.partsRailWidth]. Without a start inset,
 * because the main rail already stands between it and the window's edge.
 */
@Composable
internal fun PartsSideRail(
    width: Dp,
    selected: RubricPart,
    onSelect: (RubricPart) -> Unit,
    colors: PartsNavigationColors,
    modifier: Modifier = Modifier,
) {
    RailSurface(
        width = width,
        containerColor = colors.container,
        contentColor = colors.items.unselected,
        startInsets = WindowInsets(0),
        modifier = modifier,
    ) {
        ScrollingRailColumn(items = RubricPart.entries, selected = selected, spacing = 0.dp) { part ->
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
private fun PartsSideRailPreview(darkTheme: Boolean, isEditing: Boolean) = AppTheme(darkTheme = darkTheme) {
    PartsSideRail(
        width = 60.dp,
        selected = RubricPart.Evaluations,
        onSelect = {},
        colors = if (isEditing) editingPartsColors() else neutralPartsColors(),
    )
}

@Preview(heightDp = 312)
@Composable
private fun PartsSideRailLightPreview() = PartsSideRailPreview(darkTheme = false, isEditing = false)

@Preview(heightDp = 312, fontScale = 2f)
@Composable
private fun PartsSideRailEditingDarkPreview() = PartsSideRailPreview(darkTheme = true, isEditing = true)
