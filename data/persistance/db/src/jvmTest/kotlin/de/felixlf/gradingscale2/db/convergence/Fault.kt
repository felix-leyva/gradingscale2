package de.felixlf.gradingscale2.db.convergence

/** What goes wrong while devices sync. A test counts one only when it took effect. */
internal enum class Fault {
    OFFLINE,

    /** The request was applied, its answer is lost. */
    LOST_ANSWER,

    /** The request never arrives. */
    DROPPED_REQUEST,

    /** A batch without an answer, which arrives long after it. */
    LATE_COPY,
    SMALL_PAGE,

    /** Another device writes while this one is between two pages of a pull. */
    ACTION_BETWEEN_PAGES,
    KILL_BEFORE_REQUEST,
    KILL_AFTER_ANSWER,

    /** The app ends at a write to its database. */
    WRITE_KILL,

    /** The server refuses rows that its rules allow, as rules with a mistake would. */
    REFUSED_PUSH,

    /** Only with the real worker, which can also be in the background. */
    HIDDEN,
    APP_KILLED,
}
