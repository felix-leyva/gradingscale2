package de.felixlf.gradingscale2.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import de.felixlf.gradingscale2.feature.settings.api.SettingsWindowEntry
import org.koin.compose.koinInject

/**
 * Hosts the settings window above the navigation, so it survives a change of tab or window size. In every build, so it stands
 * outside `AccountHost` and never asks for the release switch. The window is asked for only while it is open. [content] gets
 * a callback that stays the same, or the screens would be built again.
 */
@Composable
internal fun SettingsHost(content: @Composable (isOpen: Boolean, onOpen: () -> Unit) -> Unit) {
    var isOpen by rememberSaveable { mutableStateOf(false) }
    val onOpen = remember { { isOpen = true } }

    content(isOpen, onOpen)

    if (isOpen) {
        val settingsWindow = koinInject<SettingsWindowEntry>()
        settingsWindow(onDismiss = { isOpen = false })
    }
}
