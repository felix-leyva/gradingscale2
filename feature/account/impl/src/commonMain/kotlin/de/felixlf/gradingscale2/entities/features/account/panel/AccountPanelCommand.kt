package de.felixlf.gradingscale2.entities.features.account.panel

import de.felixlf.gradingscale2.entities.usecases.account.SignOutLoss

internal sealed interface AccountPanelCommand {
    data object SyncNow : AccountPanelCommand

    /** Asks before the sign-out. */
    data object AskSignOut : AccountPanelCommand

    data object StaySignedIn : AccountPanelCommand

    data class ChooseLocalData(val removes: Boolean) : AccountPanelCommand

    /** With the data as chosen. */
    data object SignOut : AccountPanelCommand

    /** After a removal was not possible or would have lost something. */
    data object SignOutAndKeep : AccountPanelCommand

    /** Agrees to the [loss] that the question named, and to no other. */
    data class SignOutAndLose(val loss: SignOutLoss) : AccountPanelCommand

    /** Has read that the data is still here. */
    data object Close : AccountPanelCommand

    /** Answer to [AccountPanelUIEvent.LeaveScreens]: nothing can write any more and the window is open. */
    data object ScreensLeft : AccountPanelCommand

    /** Answer to [AccountPanelUIEvent.LeaveScreens]: nobody can tell whether the window is closing. */
    data object MayBeClosing : AccountPanelCommand

    data object Dismissed : AccountPanelCommand
}
