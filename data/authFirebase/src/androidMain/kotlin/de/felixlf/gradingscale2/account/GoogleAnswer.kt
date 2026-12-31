package de.felixlf.gradingscale2.account

/** How one [GoogleAttempt] ended. No data classes: their text would quote the token. */
internal sealed interface GoogleAnswer {
    val state: String

    class Token(override val state: String, val idToken: String) : GoogleAnswer

    /** Google or the teacher said no; [error] is Google's word for it. */
    class Refused(override val state: String, val error: String) : GoogleAnswer

    /** Our own: the teacher came back without an answer, or it took too long. */
    class Cancelled(override val state: String) : GoogleAnswer
}
