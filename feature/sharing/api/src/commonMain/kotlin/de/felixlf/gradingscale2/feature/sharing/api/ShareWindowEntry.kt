package de.felixlf.gradingscale2.feature.sharing.api

import androidx.compose.runtime.Composable

/**
 * Sheet or dialog to share a public copy of [ShareTarget]. It closes at once on [invoke]'s onDismiss; a call which is
 * still running finishes anyway and reports by snackbar. [invoke]'s signInWindow is the sign-in sheet, passed in by the
 * app so that sharing never depends on accounts; null offers no "Sign in".
 */
fun interface ShareWindowEntry {
    @Composable
    operator fun invoke(
        target: ShareTarget,
        onDismiss: () -> Unit,
        signInWindow: (@Composable (onDismiss: () -> Unit) -> Unit)?,
    )
}
