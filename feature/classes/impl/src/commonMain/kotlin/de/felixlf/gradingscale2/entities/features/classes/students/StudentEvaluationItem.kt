package de.felixlf.gradingscale2.entities.features.classes.students

import de.felixlf.gradingscale2.entities.rubric.StudentGradingStatus

/** One evaluation of the student (archived classes included, spec §5.2): "9b · Oral exam, year 9", % and grade. */
internal data class StudentEvaluationItem(
    val evaluationId: String,
    val name: String,
    val className: String,
    /** null = the rubric is missing ("9b · Rubric missing"). */
    val rubricName: String?,
    /** null = no result can be computed (rubric or scale missing): no status shown. */
    val status: StudentGradingStatus?,
    /** Complete only: "84", written with the scale of the rubric so that it never reads as another grade. */
    val percentText: String?,
) {
    val gradeName: String? = (status as? StudentGradingStatus.Complete)?.grade?.namedGrade
    val isUnreadable: Boolean = status is StudentGradingStatus.Unreadable
}
