package de.felixlf.gradingscale2.entities.usecases.account

enum class CancelDeletionResult {
    /** Not marked now. A late request can still arrive, so every opening asks the server again. */
    Cancelled,

    TooLate,

    /** No answer: the deletion stays unfinished. */
    Unknown,
}
