package de.felixlf.gradingscale2.entities.features.sharing

/** Why the stored item cannot be shared at all. */
internal enum class ShareBlocker {
    Missing,
    Unreadable,
    Draft,
    NoScale,
    Damaged,
    NoGrades,
}
