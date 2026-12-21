package de.felixlf.gradingscale2.store

/** Old grade owner: student ids were only unique per evaluation before classes existed. */
internal data class LegacyGradeKey(
    private val evaluationId: String,
    private val oldStudentId: String,
)
