package de.felixlf.gradingscale2.feature.classes.api

import androidx.compose.runtime.Composable

/**
 * The New class window (empty or copy), opened by another feature that needs a class right away (rubric "New
 * evaluation"). It picks phone sheet or desktop dialog itself. [onCreated] answers the new class id; no success snackbar
 * is shown, because it would sit under the caller's reopened window. [onDismiss] = closed without a new class.
 */
fun interface NewClassWindowEntry {
    @Composable
    operator fun invoke(
        onCreated: (classId: String) -> Unit,
        onDismiss: () -> Unit,
    )
}
