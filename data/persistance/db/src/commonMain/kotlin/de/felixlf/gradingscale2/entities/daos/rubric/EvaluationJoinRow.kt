package de.felixlf.gradingscale2.entities.daos.rubric

/**
 * One evaluation ⟕ roster row. SQLDelight fills it through its constructor, by position: the parameters must stay in the
 * order of the selected columns of the ...WithStudents queries.
 */
internal data class EvaluationJoinRow(
    val evaluationId: String,
    val rubricId: String,
    val evaluationName: String,
    val classId: String,
    val className: String,
    val studentId: String?,
    val studentName: String?,
    val leftClass: Long?,
)
