package de.felixlf.gradingscale2.feature.export.api

import androidx.compose.runtime.Composable

/**
 * "Export my data" as a sheet or dialog. It calls [invoke]'s `onDismiss` when the teacher closes it.
 *
 * Closing it at any time is safe: no further dialog of the system opens then. A file whose writing has started is still
 * finished, and a file which is saved stays.
 */
fun interface ExportWindowEntry {
    @Composable
    operator fun invoke(onDismiss: () -> Unit)
}
