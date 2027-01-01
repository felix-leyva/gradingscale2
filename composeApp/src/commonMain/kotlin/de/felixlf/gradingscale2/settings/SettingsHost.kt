package de.felixlf.gradingscale2.settings

import androidx.compose.runtime.Composable
import de.felixlf.gradingscale2.feature.settings.api.SettingsWindowEntry
import org.koin.compose.koinInject

/**
 * Hosts the settings window above the navigation, so it survives a change of tab or window size. In every build, so it never
 * asks for the release switch: without accounts it is handed no [accountRow]. The window is asked for only while it is open.
 */
@Composable
internal fun SettingsHost(state: SettingsState, accountRow: (@Composable () -> Unit)? = null) {
    if (state.isOpen) {
        val settingsWindow = koinInject<SettingsWindowEntry>()
        settingsWindow(onDismiss = state.close, accountRow = accountRow)
    }
}
