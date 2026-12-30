package de.felixlf.gradingscale2.entities.features.account.panel

internal sealed interface AccountPanelUIEvent {
    /** The panel is not for this session: the sign-in window takes its place. Sent at most once. */
    data object OpenSignIn : AccountPanelUIEvent

    /** Signed out, or another account: close. Sent at most once, and never after [OpenSignIn]. */
    data object Finished : AccountPanelUIEvent
}
