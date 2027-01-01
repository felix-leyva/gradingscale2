package de.felixlf.gradingscale2.feature.account.api

import androidx.compose.runtime.Composable

/**
 * The sheet or dialog of the first sync (#120): the question what happens with the data, and the progress. Draws nothing while
 * there is neither. Keep it composed all the time, so that it knows what happened since the sign-in.
 */
fun interface FirstSyncWindowEntry {
    /**
     * [isAllowed] is false while another account window is open, because replacing that one would cut its work off, and over the
     * settings. [isAccountWindowOpen] is only about the first: a question that was put off shows again when such a window has
     * closed. [leaveScreens] returns when no screen is open that could still write; only then an answer is given. [onShowingChange] tells whether this window is on screen, so that no other one opens over it.
     */
    @Composable
    operator fun invoke(
        isAllowed: Boolean,
        isAccountWindowOpen: Boolean,
        leaveScreens: suspend () -> Unit,
        onShowingChange: (isShowing: Boolean) -> Unit,
    )
}
