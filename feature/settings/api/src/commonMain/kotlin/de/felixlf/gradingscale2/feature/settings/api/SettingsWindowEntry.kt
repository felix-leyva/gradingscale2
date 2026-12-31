package de.felixlf.gradingscale2.feature.settings.api

import androidx.compose.runtime.Composable

/**
 * A sheet or dialog with the settings (#396), by the layout around it. In every build: it asks for nothing of accounts or
 * sync by itself. [accountRow] stands below the settings of the app; null offers none. Settings know nothing of accounts: the
 * app hands it in.
 */
fun interface SettingsWindowEntry {
    @Composable
    operator fun invoke(onDismiss: () -> Unit, accountRow: (@Composable () -> Unit)?)
}
