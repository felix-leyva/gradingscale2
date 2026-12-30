package de.felixlf.gradingscale2.entities.features.account.delete

/** The password travels in the command and is never stored; its command is not a data class so it cannot be printed. */
internal sealed interface DeleteAccountCommand {
    data class ChooseLocalData(val removes: Boolean) : DeleteAccountCommand

    /** The box "Also stop sharing". */
    data class ChooseShares(val stops: Boolean) : DeleteAccountCommand

    class DeleteWithPassword(val password: String) : DeleteAccountCommand
    data object DeleteWithGoogle : DeleteAccountCommand

    /** Goes on with a deletion that has begun, for which a proof is asked only if the server wants one. */
    data object FinishDeleting : DeleteAccountCommand
    data object CancelDeletion : DeleteAccountCommand

    /** The way out for who cannot confirm: a forgotten password is reset signed out. */
    data object SignOut : DeleteAccountCommand

    /** The teacher's word; only [DeleteAccountStep.SignInLost] asks for it. */
    data object AccountIsGone : DeleteAccountCommand
    /** Does with the data on this device what is chosen in [DeleteAccountStep.DeletedElsewhere]. */
    data object ContinueAsChosen : DeleteAccountCommand

    data object KeepLocalData : DeleteAccountCommand
    data object RemoveLocalData : DeleteAccountCommand

    /** Asks anew what is open: after a read that failed, or for the signed-in account once the data of an earlier one is settled. */
    data object ReadAgain : DeleteAccountCommand

    /** Taken also while a call runs, because they are about that call. */
    sealed interface DuringCall : DeleteAccountCommand
    data object OpenBrowserAgain : DuringCall
    data object CancelBrowser : DuringCall
    data object ScreensLeft : DuringCall

    /** Instead of [ScreensLeft], when nobody can tell whether the window is being closed: remove nothing, ask again. */
    data object MayBeClosing : DuringCall

    /** The window was closed. The deletion goes on, but nothing is removed from this device any more. */
    data object Dismissed : DuringCall
}
