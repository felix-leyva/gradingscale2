package de.felixlf.gradingscale2.sync

/** What [WaitingRowRule] decides about a row whose place is missing. */
internal enum class WaitingRowAction {
    /** Nobody can tell yet, so nothing is written. */
    WAIT,

    /** Its parent is deleted, so the row goes too, for all devices. */
    DELETE_ON_SERVER,

    /** An evaluation keeps its class and its rubric: what is missing is written again, then the evaluation. */
    REVIVE_PARENTS,

    /** A grade without its criterion: it is kept in the list of this device and deleted on the server. */
    SET_ASIDE,

    /** Taking a pupil out of a class never deletes grades: the roster row is written again, then the grade. */
    ADD_ROSTER_ROW,

    /** Its place is there now. */
    APPLY,
}
