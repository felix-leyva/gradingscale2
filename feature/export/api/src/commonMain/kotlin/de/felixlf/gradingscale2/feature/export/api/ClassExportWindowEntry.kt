package de.felixlf.gradingscale2.feature.export.api

import androidx.compose.runtime.Composable

/**
 * Hands the grades of chosen evaluations of a class over as a table: a sheet or a dialog, by the layout around it.
 *
 * Closing it is safe at any time: a dialog that waits for a place ends without a file, a write which has started finishes.
 * It closes itself after a success; the message then shows in the snackbar host of the app.
 */
fun interface ClassExportWindowEntry {
    @Composable
    operator fun invoke(classId: String, onDismiss: () -> Unit)
}
