package de.felixlf.gradingscale2.scaffold

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.navigation.Destinations
import de.felixlf.gradingscale2.theme.AppTheme

private val IndicatorHeight = 32.dp

/** The icon of a navigation item, on a pill when the item is lit. */
@Composable
internal fun NavigationIndicator(
    icon: ImageVector,
    contentDescription: String?,
    isSelected: Boolean,
    width: Dp,
    colors: CompactNavigationBarColors,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(width, IndicatorHeight)
            .clip(CircleShape)
            .then(if (isSelected) Modifier.background(colors.indicator) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (isSelected) colors.selected else colors.unselected,
        )
    }
}

@Preview
@Composable
private fun NavigationIndicatorPreview() = AppTheme {
    NavigationIndicator(
        icon = Destinations.RubricsAndClasses.icon,
        contentDescription = null,
        isSelected = true,
        width = 56.dp,
        colors = compactNavigationBarColors(),
    )
}
