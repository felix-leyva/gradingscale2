package de.felixlf.gradingscale2.entities.features.account.signin

import de.felixlf.gradingscale2.entities.models.account.AccountError

internal sealed interface SignInError {
    data object MissingEmail : SignInError

    data object MissingPassword : SignInError

    /** Only for a new password; an existing one is the server's to judge. */
    data object ShortPassword : SignInError

    data object PopupBlocked : SignInError

    data object BrowserNotOpened : SignInError

    data object BrowserTimedOut : SignInError

    data class EmailHasOtherSignIn(val email: String?) : SignInError

    data class Account(val error: AccountError) : SignInError
}
