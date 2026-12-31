package de.felixlf.gradingscale2.uicomponents

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.account.AccountIndicator
import de.felixlf.gradingscale2.uicomponents.account.AccountWarningMark

/** With more, the round clip of an `IconButton` would cut the mark. */
private val MarkOffsetX = 4.dp

/** Less than to the side, or the mark would touch the label of the rail. */
private val MarkOffsetY = 2.dp

/** The gear icon with [LocalSettingsMark], the same in titles and in the rail. The mark takes no room of its own. */
@Composable
fun SettingsGear(contentDescription: String?, tint: Color, modifier: Modifier = Modifier) {
    Box(modifier) {
        Icon(imageVector = Icons.Filled.Settings, contentDescription = contentDescription, tint = tint)
        LocalSettingsMark.current?.let { mark ->
            Box(Modifier.align(Alignment.BottomEnd).offset(MarkOffsetX, MarkOffsetY)) { mark() }
        }
    }
}

@Composable
private fun SettingsGearPreview(darkTheme: Boolean) = AppTheme(darkTheme = darkTheme) {
    Surface {
        Row(modifier = Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            listOf(AccountIndicator.Synced, AccountIndicator.ToLookAt, AccountIndicator.Expired).forEach { indicator ->
                CompositionLocalProvider(LocalSettingsMark provides { AccountWarningMark(indicator) }) {
                    SettingsGear(contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}

@Preview
@Composable
private fun SettingsGearLightPreview() = SettingsGearPreview(darkTheme = false)

@Preview
@Composable
private fun SettingsGearDarkPreview() = SettingsGearPreview(darkTheme = true)
