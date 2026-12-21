package de.felixlf.gradingscale2.store

/** Where one legacy roster line (evaluationId, oldStudentId) ended up: the global [studentId] at [position]. */
internal data class MatchedRosterEntry(
    val evaluationId: String,
    val oldStudentId: String,
    val studentId: String,
    val position: Int,
)
