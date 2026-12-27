package de.felixlf.gradingscale2.entities.sync.store

/** A pupil and an evaluation of [classId] that do not fit together: see [StoredRelations.rosterDifferences]. */
data class RosterDifference(
    val classId: String,
    val evaluationId: String,
    val studentId: String,
    val isMember: Boolean,
    val isOnRoster: Boolean,
    /** False too if there is no roster row. */
    val hasLeft: Boolean,
    val isGraded: Boolean,
)
