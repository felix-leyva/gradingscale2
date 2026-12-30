package de.felixlf.gradingscale2.entities.models.account

sealed interface AccountError {
    /** Unknown address and wrong password are one case: the server does not tell them apart. */
    data object WrongCredentials : AccountError

    data object EmailInUse : AccountError

    data object InvalidEmail : AccountError

    data object WeakPassword : AccountError

    data object UserDisabled : AccountError

    data object TooManyAttempts : AccountError

    data object Offline : AccountError

    data object NotSignedIn : AccountError

    data object SessionExpired : AccountError

    /** Development builds share their accounts with production, so they may not change one that is not on the test list. */
    data object NotATestAccount : AccountError

    /** [code] is a server code or exception type, never a message that could quote input. */
    data class Unexpected(val code: String) : AccountError
}
