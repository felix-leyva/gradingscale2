package de.felixlf.gradingscale2.feature.sharing.api

import androidx.compose.runtime.Composable

/**
 * The sharing rules as a sheet or dialog. [invoke]'s isReading offers "Close" only; else "Cancel" and "Accept and
 * continue", which stores the acceptance before onAccepted. A store which fails keeps the window open.
 */
fun interface SharingRulesWindowEntry {
    @Composable
    operator fun invoke(isReading: Boolean, onAccepted: () -> Unit, onDismiss: () -> Unit)
}
