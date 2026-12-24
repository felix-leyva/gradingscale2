package de.felixlf.gradingscale2.scaffold

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBarDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.surfaceColorAtElevation
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.navigation.Destinations
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.stringResource

private val BarHeight = 56.dp
private val BarPadding = 4.dp
private val IndicatorWidth = 56.dp

/**
 * The main bar while [PartsBar] stands above it: without labels, because the two bars together take 104 dp of a phone.
 * The icons still say their name, to screen readers and in a tooltip.
 */
@Composable
internal fun IconNavigationBar(
    selected: Destinations,
    onSelect: (Destinations) -> Unit,
    containerColor: Color,
    colors: CompactNavigationBarColors,
    modifier: Modifier = Modifier,
) {
    Surface(color = containerColor, modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(NavigationBarDefaults.windowInsets)
                .height(BarHeight)
                .padding(horizontal = BarPadding)
                .selectableGroup(),
        ) {
            Destinations.entries.forEach { destination ->
                IconBarItem(
                    destination = destination,
                    isSelected = destination == selected,
                    onClick = { onSelect(destination) },
                    colors = colors,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun IconBarItem(
    destination: Destinations,
    isSelected: Boolean,
    onClick: () -> Unit,
    colors: CompactNavigationBarColors,
    modifier: Modifier = Modifier,
) {
    val label = stringResource(destination.label)
    NavigationTooltip(text = label, isAboveItem = true, modifier = modifier) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(BarHeight)
                .selectable(selected = isSelected, onClick = onClick, role = Role.Tab),
            contentAlignment = Alignment.Center,
        ) {
            NavigationIndicator(
                icon = destination.icon,
                contentDescription = label,
                isSelected = isSelected,
                width = IndicatorWidth,
                colors = colors,
            )
        }
    }
}

@Composable
private fun IconNavigationBarPreview(darkTheme: Boolean) = AppTheme(darkTheme = darkTheme) {
    IconNavigationBar(
        selected = Destinations.RubricsAndClasses,
        onSelect = {},
        containerColor = MaterialTheme.colorScheme.surfaceColorAtElevation(3.dp),
        colors = compactNavigationBarColors(),
    )
}

@Preview(widthDp = 360)
@Composable
private fun IconNavigationBarLightPreview() = IconNavigationBarPreview(darkTheme = false)

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun IconNavigationBarHugeFontDarkPreview() = IconNavigationBarPreview(darkTheme = true)
