package de.felixlf.gradingscale2.scaffold

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.settings_title
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.fittedLabelStyle
import org.jetbrains.compose.resources.stringResource

private val ItemMinHeight = 48.dp

/** "Einstellungen" and "Configuración" need nearly the whole rail. */
private val LabelPadding = 1.dp

/**
 * Opens the settings from the bottom of [AppNavigationRail]. A button and no tab: it changes no place, so nothing lights up.
 * Without a label, or without room for it, the icon says the name: to screen readers and in a tooltip.
 */
@Composable
internal fun SettingsRailItem(showLabel: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) = CappedLabelScale {
    val name = stringResource(Res.string.settings_title)
    val labelStyle = if (showLabel) settingsLabelStyle(name, maxWidth = labelRoom()) else null
    if (labelStyle == null) {
        NavigationTooltip(text = name, isAboveItem = false, modifier = modifier) {
            SettingsRailItemContent(iconDescription = name, onClick = onClick)
        }
    } else {
        SettingsRailItemContent(iconDescription = null, onClick = onClick, modifier = modifier) {
            Text(
                text = name,
                style = labelStyle,
                color = compactNavigationBarColors().unselected,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

@Composable
private fun SettingsRailItemContent(
    iconDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    label: @Composable () -> Unit = {},
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = ItemMinHeight)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
    ) {
        Icon(
            imageVector = Icons.Filled.Settings,
            contentDescription = iconDescription,
            tint = compactNavigationBarColors().unselected,
        )
        label()
    }
}

private fun labelRoom(): Dp = checkNotNull(NavigationLayout.LabelRail.railWidth) - RailBorderWidth - LabelPadding * 2

/** Its own size: at the one of the tabs the German word is wider than the rail, and the tabs must not shrink for it. */
@Composable
private fun settingsLabelStyle(text: String, maxWidth: Dp): TextStyle? =
    fittedLabelStyle(text, MaterialTheme.typography.labelMedium, maxWidth)
        ?: fittedLabelStyle(text, MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.sp), maxWidth)

@Composable
private fun SettingsRailItemPreview(darkTheme: Boolean) = AppTheme(darkTheme = darkTheme) {
    Surface {
        Column {
            Box(Modifier.width(79.dp)) { SettingsRailItem(showLabel = true, onClick = {}) }
            Box(Modifier.width(59.dp)) { SettingsRailItem(showLabel = false, onClick = {}) }
        }
    }
}

@Preview
@Composable
private fun SettingsRailItemLightPreview() = SettingsRailItemPreview(darkTheme = false)

@Preview(locale = "de", fontScale = 2f)
@Composable
private fun SettingsRailItemHugeFontDarkPreview() = SettingsRailItemPreview(darkTheme = true)
