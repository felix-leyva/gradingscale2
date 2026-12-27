package de.felixlf.gradingscale2.entities.models.account

/** Whether the account may be gone matters more to the caller than why the call failed. */
sealed interface DeleteAccountError {
    /** Too long since the last sign-in: confirm it, then call again. The account is still there. */
    data object NeedsFreshSignIn : DeleteAccountError

    /** Nothing was sent, or the server said no: this call did not delete the account. */
    data class Refused(val error: AccountError) : DeleteAccountError

    /** The account may be gone. */
    data class Unclear(val error: AccountError) : DeleteAccountError
}
