package de.felixlf.gradingscale2.feature.account.api

import androidx.compose.runtime.Composable

/**
 * Sheet or dialog to delete the account, to finish a deletion that was interrupted, or to decide about the data it left on
 * this device. Not a step of [SignInWindowEntry], because notices open it too. Keep it composed until it calls back: like
 * there, a window closed during a call hides at once and lets the call finish.
 */
fun interface DeleteAccountWindowEntry {
    /**
     * [onSignIn] takes the place of [onDismiss] when only a new sign-in can go on. [leaveScreens] returns when no screen is
     * open that could still write; only then the data is removed.
     */
    @Composable
    operator fun invoke(onDismiss: () -> Unit, onSignIn: () -> Unit, leaveScreens: suspend () -> Unit)
}
