package de.felixlf.gradingscale2.entities.features.account.setup

internal sealed interface FirstSyncCommand {
    data class ChooseAccountOnly(val usesAccountOnly: Boolean) : FirstSyncCommand
    data class ChooseReplace(val replaces: Boolean) : FirstSyncCommand
    data object Continue : FirstSyncCommand

    /** "Cancel and stay signed out". */
    data object Cancel : FirstSyncCommand

    /** The teacher closed the sheet or dialog with back or beside it. */
    data object Dismissed : FirstSyncCommand

    /** No screen can write any more, and the window is still there. */
    data object ScreensLeft : FirstSyncCommand

    /** The window may be on its way out: nothing is answered. */
    data object MayBeClosing : FirstSyncCommand

    data object TryAgain : FirstSyncCommand
    data object Close : FirstSyncCommand
    data object ContinueInBackground : FirstSyncCommand

    /** Whether another account window leaves room for this one. */
    data class Allow(val isAllowed: Boolean) : FirstSyncCommand
}
