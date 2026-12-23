package de.felixlf.gradingscale2.feature.classes.api

import androidx.compose.runtime.Composable

/**
 * Name and students of one class as a sheet or dialog, so an evaluation can fix its class without leaving. Every change
 * is saved at once, so [onDismiss] only closes it. It picks phone sheet or desktop dialog itself and shows the app's
 * snackbars while it is open: the caller must not show them then, they would be under this window or appear twice.
 */
fun interface EditClassWindowEntry {
    @Composable
    operator fun invoke(classId: String, onDismiss: () -> Unit)
}
