package de.felixlf.gradingscale2.entities.sync

enum class KeyProblem {
    TOO_LONG,

    /** An id with an unpaired surrogate has no UTF-8 form, so it could not be read back. */
    UNENCODABLE,
    UNKNOWN_COLLECTION,
    MALFORMED,
}
