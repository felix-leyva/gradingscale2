package de.felixlf.gradingscale2.feature.export.api

import androidx.compose.runtime.Composable

/**
 * Hands the results of one evaluation over as a table: a sheet or a dialog, by the layout around it.
 *
 * Closing it is safe at any time: a dialog that waits for a place ends without a file, a write which has started finishes.
 * It closes itself after a success; the message then shows in the snackbar host of the app.
 */
fun interface EvaluationExportWindowEntry {
    @Composable
    operator fun invoke(evaluationId: String, onDismiss: () -> Unit)
}
