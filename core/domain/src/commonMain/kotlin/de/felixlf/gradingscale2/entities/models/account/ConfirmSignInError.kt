package de.felixlf.gradingscale2.entities.models.account

/** Apart from [ProviderSignInError], because a sign-in can never end with another account than the signed-in one. */
sealed interface ConfirmSignInError {
    /** The teacher closed the dialog: no message. */
    data object Cancelled : ConfirmSignInError

    data object PopupBlocked : ConfirmSignInError

    data object OtherAccount : ConfirmSignInError

    data class Failed(val error: AccountError) : ConfirmSignInError
}
