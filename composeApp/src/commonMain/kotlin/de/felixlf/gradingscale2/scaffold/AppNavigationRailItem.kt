package de.felixlf.gradingscale2.scaffold

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.navigation.Destinations
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.stringResource

/** Also the touch target of an item without a label; five of them fit a phone on its side. */
private val ItemMinHeight = 48.dp
private val IndicatorWidth = 52.dp

/** Without a [labelStyle] the item is an icon that still says its name: to screen readers and in a tooltip. */
@Composable
internal fun AppNavigationRailItem(
    icon: ImageVector,
    label: String,
    isSelected: Boolean,
    labelStyle: TextStyle?,
    onClick: () -> Unit,
    colors: CompactNavigationBarColors,
    modifier: Modifier = Modifier,
) {
    if (labelStyle == null) {
        NavigationTooltip(text = label, isAboveItem = false, modifier = modifier) {
            RailItemContent(icon, isSelected, onClick, colors, iconDescription = label)
        }
    } else {
        RailItemContent(icon, isSelected, onClick, colors, iconDescription = null, modifier = modifier) {
            Text(
                text = label,
                style = labelStyle,
                color = if (isSelected) colors.selectedLabel else colors.unselected,
                textAlign = TextAlign.Center,
                maxLines = 2,
            )
        }
    }
}

@Composable
private fun RailItemContent(
    icon: ImageVector,
    isSelected: Boolean,
    onClick: () -> Unit,
    colors: CompactNavigationBarColors,
    iconDescription: String?,
    modifier: Modifier = Modifier,
    label: @Composable () -> Unit = {},
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = ItemMinHeight)
            .selectable(selected = isSelected, onClick = onClick, role = Role.Tab)
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
    ) {
        NavigationIndicator(
            icon = icon,
            contentDescription = iconDescription,
            isSelected = isSelected,
            width = IndicatorWidth,
            colors = colors,
        )
        label()
    }
}

@Preview
@Composable
private fun AppNavigationRailItemPreview() = AppTheme {
    Column(Modifier.width(80.dp)) {
        listOf(MaterialTheme.typography.labelMedium, null).forEach { labelStyle ->
            AppNavigationRailItem(
                icon = Destinations.WeightedGradeCalculator.icon,
                label = stringResource(Destinations.WeightedGradeCalculator.label),
                isSelected = true,
                labelStyle = labelStyle,
                onClick = {},
                colors = compactNavigationBarColors(),
            )
        }
    }
}
