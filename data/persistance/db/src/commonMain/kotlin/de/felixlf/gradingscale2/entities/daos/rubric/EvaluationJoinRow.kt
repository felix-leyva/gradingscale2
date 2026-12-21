package de.felixlf.gradingscale2.entities.daos.rubric

internal data class EvaluationJoinRow(
    val evaluationId: String,
    val rubricId: String,
    val evaluationName: String,
    val classId: String,
    val className: String,
    val studentId: String?,
    val studentName: String?,
    val studentPosition: Long?,
    val leftClass: Long?,
)
