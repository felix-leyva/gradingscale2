package de.felixlf.gradingscale2.feature.account.api

import androidx.compose.runtime.Composable

/**
 * Sheet or dialog to sign in. Keep it composed until [invoke]'s onDismiss: a window closed during a call hides at once
 * but lets the call finish first, because cancelling it could leave an account without its session or confirmation mail.
 * A wait for the browser (desktop Google) is the exception: closing cancels it.
 */
fun interface SignInWindowEntry {
    /**
     * Ends with exactly one of the callbacks. [onDeleteAccount] takes the place of onDismiss: the teacher asked for it, or the
     * account signed in to is half deleted. [onSettings] takes it too, and so does [onMySharedItems], which is null where the app
     * offers no sharing.
     */
    @Composable
    operator fun invoke(onDismiss: () -> Unit, onDeleteAccount: () -> Unit, onSettings: () -> Unit, onMySharedItems: (() -> Unit)?)
}
