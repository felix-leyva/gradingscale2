package de.felixlf.gradingscale2.webmigration

internal data class LegacyCriterionGradeKey(
    private val evaluationId: String,
    private val studentId: String,
    private val criterionId: String,
)
