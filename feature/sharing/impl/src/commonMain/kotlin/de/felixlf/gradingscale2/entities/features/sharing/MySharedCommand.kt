package de.felixlf.gradingscale2.entities.features.sharing

import de.felixlf.gradingscale2.entities.sharing.ShareId

internal sealed interface MySharedCommand {
    data object Load : MySharedCommand

    data object Retry : MySharedCommand

    data class AskStop(val id: ShareId) : MySharedCommand

    data object CancelStop : MySharedCommand

    data object ConfirmStop : MySharedCommand

    /** The window is gone: a stop which is still running reports by snackbar. */
    data object Leave : MySharedCommand
}
