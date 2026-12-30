package de.felixlf.gradingscale2.uicomponents

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.settings_title
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.stringResource

/** The gear in the title of a screen; it looks like the "?" beside it. The navigation rail has an item of its own. */
@Composable
fun SettingsButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    IconButton(onClick = onClick, modifier = modifier) {
        Icon(
            imageVector = Icons.Filled.Settings,
            contentDescription = stringResource(Res.string.settings_title),
            tint = MaterialTheme.colorScheme.primary,
        )
    }
}

@Preview
@Composable
private fun SettingsButtonPreview() = AppTheme(darkTheme = false) {
    Surface { SettingsButton(onClick = {}) }
}
