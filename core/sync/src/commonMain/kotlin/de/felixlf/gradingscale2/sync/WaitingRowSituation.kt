package de.felixlf.gradingscale2.sync

/** What [WaitingRowRule] has to know about a parked row. "Dead" is a parent that the server has as deleted. */
internal data class WaitingRowSituation(
    /**
     * A newer app wrote it, it is stored here in another version, or nobody can say what became of a parent or its rubric.
     * So it is for the member of a class that a waiting evaluation wants back.
     */
    val isInDoubt: Boolean,
    /** Not the class of an evaluation nor the roster row of a grade: these two can come back. */
    val hasDeadParent: Boolean,
    /** An evaluation that misses only its class, whose content is known. */
    val canBringClassBack: Boolean,
    /** A grade whose evaluation and pupil are here, on a criterion that neither this device nor the server has. */
    val hasLostCriterion: Boolean,
    /** A grade that has all but the roster row. */
    val missesOnlyRosterRow: Boolean,
    /** All parents are here, and the criterion of a grade. */
    val hasPlace: Boolean,
)
