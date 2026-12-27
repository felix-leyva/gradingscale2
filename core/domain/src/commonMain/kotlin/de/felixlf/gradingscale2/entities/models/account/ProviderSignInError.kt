package de.felixlf.gradingscale2.entities.models.account

/** Apart from [AccountError], because calls for a signed-in account can never end like this. */
sealed interface ProviderSignInError {
    /** The teacher closed the dialog: no message. */
    data object Cancelled : ProviderSignInError

    data object PopupBlocked : ProviderSignInError

    /** The address has an account with another way to sign in. [email] is what #104 shows; null if not told. */
    data class EmailHasOtherSignIn(val email: String?) : ProviderSignInError

    /** The computer's browser could not be opened. */
    data object BrowserNotOpened : ProviderSignInError

    /** Nothing came back from the browser in time. */
    data object BrowserTimedOut : ProviderSignInError

    data class Failed(val error: AccountError) : ProviderSignInError
}
