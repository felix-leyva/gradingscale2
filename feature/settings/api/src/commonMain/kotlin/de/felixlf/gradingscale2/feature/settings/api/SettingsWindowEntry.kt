package de.felixlf.gradingscale2.feature.settings.api

import androidx.compose.runtime.Composable

/**
 * A sheet or dialog with the settings (#396), by the layout around it. In every build: it asks for nothing of accounts or
 * sync, so it may be opened from an account window, but only after that one has closed.
 */
fun interface SettingsWindowEntry {
    @Composable
    operator fun invoke(onDismiss: () -> Unit)
}
