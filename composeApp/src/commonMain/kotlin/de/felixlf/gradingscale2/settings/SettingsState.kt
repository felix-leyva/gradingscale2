package de.felixlf.gradingscale2.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue

/** Whether the settings are open. [open] and [close] stay the same instances, or every screen would be built again. */
@Stable
internal class SettingsState(isOpenAtStart: Boolean = false) {
    var isOpen: Boolean by mutableStateOf(isOpenAtStart)
        private set

    val open: () -> Unit = { isOpen = true }

    val close: () -> Unit = { isOpen = false }

    companion object {
        val Saver: Saver<SettingsState, Boolean> = Saver(save = { it.isOpen }, restore = { SettingsState(it) })
    }
}

/** Survives the end of the process: the window can lead to the browser, where Android may end the app. */
@Composable
internal fun rememberSettingsState(): SettingsState = rememberSaveable(saver = SettingsState.Saver) { SettingsState() }
