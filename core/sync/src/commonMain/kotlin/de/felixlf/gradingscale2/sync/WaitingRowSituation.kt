package de.felixlf.gradingscale2.sync

/** What [WaitingRowRule] has to know about a parked row. "Dead" is a parent that the server has as deleted. */
internal data class WaitingRowSituation(
    /**
     * A member, roster row or grade whose pupil is gone here and on the server, with no living version parked. It goes, whatever
     * becomes of its evaluation or class. False for a newer schema: the server would refuse the tombstone.
     */
    val hasDeadPupil: Boolean,
    /**
     * A newer app wrote it, it is stored here in another version, or nobody can say what became of a parent or its rubric.
     * So it is for the member of a class that a waiting evaluation wants back. An evaluation that is stored in another version
     * is in no doubt: it moved, and is taken over like any newer row.
     */
    val isInDoubt: Boolean,
    /** Neither a parent of an evaluation nor the roster row of a grade: these can come back. */
    val hasDeadParent: Boolean,
    /** An evaluation that misses its rubric, its class or both, and the content of all it misses is known. */
    val canBringParentsBack: Boolean,
    /**
     * A grade whose evaluation and pupil are here, on a criterion that neither this device nor the server has. Not while the
     * evaluation or its rubric has an unsent change here: then this device does not know what the server's version has.
     */
    val hasLostCriterion: Boolean,
    /** A grade that has all but the roster row. */
    val missesOnlyRosterRow: Boolean,
    /** All parents are here, and the criterion of a grade. */
    val hasPlace: Boolean,
)
