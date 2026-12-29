package de.felixlf.gradingscale2.entities.models.account

/** How adding or removing a way to sign in can fail. */
sealed interface ChangeSignInError {
    /** The teacher closed Google's page: no message. */
    data object Cancelled : ChangeSignInError

    data object PopupBlocked : ChangeSignInError

    /** The server wants a recent sign-in first: confirm with [SignInProof], then try again. */
    data object NeedsFreshSignIn : ChangeSignInError

    /** The chosen Google account, or its address, belongs to another account of the app. */
    data object UsedByAnotherAccount : ChangeSignInError

    /**
     * Nothing is added while the account's address is unconfirmed: with a password on it, the server rules would refuse
     * its sync although the account looks like a Google one (architecture §13.5).
     */
    data object EmailNotConfirmed : ChangeSignInError

    /** Without any way to sign in, nobody could reach the account again. */
    data object LastMethod : ChangeSignInError

    data class Failed(val error: AccountError) : ChangeSignInError
}
