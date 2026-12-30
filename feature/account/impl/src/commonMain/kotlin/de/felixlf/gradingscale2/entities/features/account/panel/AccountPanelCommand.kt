package de.felixlf.gradingscale2.entities.features.account.panel

internal sealed interface AccountPanelCommand {
    data object SyncNow : AccountPanelCommand

    /** Asks before the sign-out. */
    data object AskSignOut : AccountPanelCommand

    data object StaySignedIn : AccountPanelCommand

    /** Keeps the data on this device; removing it comes with its own choice (#121, third part). */
    data object SignOut : AccountPanelCommand
}
