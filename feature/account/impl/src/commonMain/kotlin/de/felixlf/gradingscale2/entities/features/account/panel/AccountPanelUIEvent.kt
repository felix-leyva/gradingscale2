package de.felixlf.gradingscale2.entities.features.account.panel

internal sealed interface AccountPanelUIEvent {
    /** The panel is not for this session: the sign-in window takes its place. Sent at most once. */
    data object OpenSignIn : AccountPanelUIEvent

    /** The delete window takes its place: it asks about the data of a deleted account, or finishes a deletion. Sent at most once. */
    data object OpenDeletion : AccountPanelUIEvent

    /**
     * The data on this device is about to be removed: leave every screen that could still write, wait until the window stands
     * still and answer with [AccountPanelCommand.ScreensLeft] or [AccountPanelCommand.MayBeClosing].
     */
    data object LeaveScreens : AccountPanelUIEvent

    /** Signed out, or another account: close. Sent at most once, and never after [OpenSignIn]. */
    data object Finished : AccountPanelUIEvent
}
