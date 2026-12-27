package de.felixlf.gradingscale2.sync

/** What [RosterRule] decides about a pupil on the roster of an evaluation. */
internal enum class RosterAction {
    NOTHING,

    /** A new row at the end. */
    ADD,

    /** A member again. */
    REJOIN,

    /** Marked as "no longer in the class", because the grades stay. */
    LEAVE,

    /** The row has no grade, so it goes. */
    REMOVE,
}
