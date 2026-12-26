package de.felixlf.gradingscale2.entities.sync

/** Deliberately without a message: parser texts quote the row, and pupil names must not reach logs. */
enum class DecodeProblem {
    BAD_ENVELOPE,
    BAD_KEY,
    UNKNOWN_COLLECTION,

    /** A field is missing or has the wrong type. */
    MALFORMED,
    INVALID_VALUE,

    /** `c` or the ids in `v` name another row than the key. */
    KEY_MISMATCH,
}
