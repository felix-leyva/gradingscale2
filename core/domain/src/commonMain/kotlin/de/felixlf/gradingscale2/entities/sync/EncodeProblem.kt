package de.felixlf.gradingscale2.entities.sync

/** Why a row cannot be sent. The names are stored (`syncable.last_error`): never rename one. */
enum class EncodeProblem {
    KEY_TOO_LONG,
    KEY_UNENCODABLE,
    INVALID_VALUE,
}
