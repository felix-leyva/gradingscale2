package de.felixlf.gradingscale2.scaffold

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.surfaceColorAtElevation
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.felixlf.gradingscale2.navigation.Destinations
import de.felixlf.gradingscale2.navigation.RubricPart
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.stringResource

private val GroupMargin = 2.dp
private val GroupPadding = 8.dp
private val LabelPadding = 1.dp
private val GroupShape = RoundedCornerShape(16.dp)

/**
 * The parts of "Rubrics & Classes" inside [AppNavigationRail], under their lit item. Its labels show and stop growing
 * together with the labels of the rail.
 */
@Composable
internal fun RailPartsGroup(
    layout: NavigationLayout,
    selected: RubricPart,
    onSelect: (RubricPart) -> Unit,
    colors: PartsNavigationColors,
    modifier: Modifier = Modifier,
) {
    val railWidth = layout.railWidth ?: return
    Surface(
        color = colors.container,
        contentColor = colors.items.unselected,
        shape = GroupShape,
        modifier = modifier.fillMaxWidth().padding(horizontal = GroupMargin),
    ) {
        CappedLabelScale {
            val labelStyle = if (layout.showsRailLabels) {
                railLabelStyle(
                    labels = RubricPart.entries.map { stringResource(it.label) },
                    maxWidth = railWidth - RailBorderWidth - (GroupMargin + LabelPadding) * 2,
                    // "Evaluations" fills the whole width: letters set apart would not fit with a wide font.
                    style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 0.sp),
                )
            } else {
                null
            }
            Column(
                modifier = Modifier.padding(vertical = GroupPadding).selectableGroup(),
                verticalArrangement = Arrangement.spacedBy(railItemSpacing(labelStyle)),
            ) {
                RubricPart.entries.forEach { part ->
                    AppNavigationRailItem(
                        icon = part.icon,
                        label = stringResource(part.label),
                        isSelected = part == selected,
                        labelStyle = labelStyle,
                        onClick = { onSelect(part) },
                        colors = colors.items,
                    )
                }
            }
        }
    }
}

/** Inside the rail, under the item it belongs to. */
@Composable
private fun RailPartsGroupPreview(layout: NavigationLayout, darkTheme: Boolean, isEditing: Boolean) = AppTheme(darkTheme = darkTheme) {
    AppNavigationRail(
        layout = layout,
        selected = Destinations.RubricsAndClasses,
        onSelect = {},
        containerColor = MaterialTheme.colorScheme.surfaceColorAtElevation(3.dp),
        colors = compactNavigationBarColors(),
        belowSelected = {
            RailPartsGroup(
                layout = layout,
                selected = RubricPart.Rubrics,
                onSelect = {},
                colors = if (isEditing) editingPartsColors() else neutralRailPartsColors(),
            )
        },
    )
}

@Preview(heightDp = 800)
@Composable
private fun RailPartsGroupLightPreview() = RailPartsGroupPreview(NavigationLayout.LabelRail, darkTheme = false, isEditing = false)

@Preview(heightDp = 640, fontScale = 2f)
@Composable
private fun RailPartsGroupHugeFontDarkPreview() = RailPartsGroupPreview(NavigationLayout.LabelRail, darkTheme = true, isEditing = true)

@Preview(heightDp = 560)
@Composable
private fun RailPartsGroupIconsPreview() = RailPartsGroupPreview(NavigationLayout.IconRail, darkTheme = false, isEditing = true)
