package de.felixlf.gradingscale2.entities.usecases.classes

import de.felixlf.gradingscale2.entities.rubric.StudentGradingStatus

/**
 * Every evaluation whose roster lists the student, leavers and archived classes included (§5.2, §5.5), in evaluation
 * storage order; except those they left without a grade, which the evaluation does not list either (RosterOrder).
 * [rubricName] null only when the rubric is missing; [status] null when no result can be computed (rubric or scale
 * missing). The UI formats Complete with gradedPercentage + Truncate (clean-code-kotlin §5).
 */
data class StudentEvaluationSummary(
    val evaluationId: String,
    val evaluationName: String,
    val classId: String,
    val className: String,
    val rubricName: String?,
    val leftClass: Boolean,
    val hasGrades: Boolean,
    val status: StudentGradingStatus?,
)
