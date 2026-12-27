package de.felixlf.gradingscale2.entities.sharing

/**
 * Carries no texts from the server or an exception: their messages can quote the URL with the token. A word the teacher
 * typed is allowed.
 */
sealed interface SharingError {
    data object Unreachable : SharingError

    /** The account's session ended. Sharing must not go on as the anonymous session without the teacher knowing. */
    data object SignInNeeded : SharingError

    /** Sharing is switched off on the server, for everyone or for sessions without an account. */
    data object Disabled : SharingError

    /** The server takes one share per identity in 30 seconds. */
    data object TooSoon : SharingError

    data object NotFound : SharingError

    data object NewerApp : SharingError

    data object Unreadable : SharingError

    data object TooLarge : SharingError

    data class Invalid(val problem: ShareProblem) : SharingError

    data object Rejected : SharingError

    /** A word which is not published; [word] is as typed. */
    data class BlockedWord(val word: String, val place: SharedTextPlace) : SharingError
}
