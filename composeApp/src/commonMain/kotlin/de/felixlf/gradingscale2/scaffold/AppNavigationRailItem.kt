package de.felixlf.gradingscale2.scaffold

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.navigation.Destinations
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.stringResource

/** Also the touch target of an item without a label; six of them fit a phone on its side. */
private val ItemMinHeight = 48.dp
private val IndicatorWidth = 52.dp
private val IndicatorHeight = 32.dp

/** Without a [labelStyle] the item is an icon that still says its name: to screen readers and in a tooltip. */
@Composable
internal fun AppNavigationRailItem(
    destination: Destinations,
    isSelected: Boolean,
    labelStyle: TextStyle?,
    onClick: () -> Unit,
    colors: CompactNavigationBarColors,
    modifier: Modifier = Modifier,
) {
    val label = stringResource(destination.label)
    if (labelStyle == null) {
        WithTooltip(text = label, modifier = modifier) {
            RailItemContent(destination, isSelected, onClick, colors, iconDescription = label)
        }
    } else {
        RailItemContent(destination, isSelected, onClick, colors, iconDescription = null, modifier = modifier) {
            Text(
                text = label,
                style = labelStyle,
                color = if (isSelected) colors.selected else colors.unselected,
                textAlign = TextAlign.Center,
                maxLines = 2,
            )
        }
    }
}

@Composable
private fun RailItemContent(
    destination: Destinations,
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
        Box(
            modifier = Modifier
                .size(IndicatorWidth, IndicatorHeight)
                .clip(CircleShape)
                .then(if (isSelected) Modifier.background(colors.indicator) else Modifier),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = destination.icon,
                contentDescription = iconDescription,
                tint = if (isSelected) colors.selected else colors.unselected,
            )
        }
        label()
    }
}

/** The Box carries the [modifier], because TooltipBox puts its own one on an inner node, not on the item's place. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WithTooltip(text: String, modifier: Modifier, content: @Composable () -> Unit) {
    Box(modifier = modifier) {
        TooltipBox(
            positionProvider = TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.End),
            tooltip = { PlainTooltip { Text(text) } },
            state = rememberTooltipState(),
            content = content,
        )
    }
}

@Preview
@Composable
private fun AppNavigationRailItemPreview() = AppTheme {
    Column(Modifier.width(80.dp)) {
        listOf(MaterialTheme.typography.labelMedium, null).forEach { labelStyle ->
            AppNavigationRailItem(
                destination = Destinations.WeightedGradeCalculator,
                isSelected = true,
                labelStyle = labelStyle,
                onClick = {},
                colors = compactNavigationBarColors(),
            )
        }
    }
}
