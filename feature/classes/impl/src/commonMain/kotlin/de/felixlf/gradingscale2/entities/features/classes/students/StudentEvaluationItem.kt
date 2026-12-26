package de.felixlf.gradingscale2.entities.features.classes.students

import de.felixlf.gradingscale2.entities.rubric.StudentGradingStatus
import de.felixlf.gradingscale2.utils.gradedPercentText

/** One evaluation of the student (archived classes included, spec §5.2): "9b · Oral exam, year 9", % and grade. */
internal data class StudentEvaluationItem(
    val evaluationId: String,
    val name: String,
    val className: String,
    /** null = the rubric is missing ("9b · Rubric missing"). */
    val rubricName: String?,
    /** null = no result can be computed (rubric or scale missing): no status shown. */
    val status: StudentGradingStatus?,
) {
    private val complete: StudentGradingStatus.Complete? = status as? StudentGradingStatus.Complete

    /** The value the grade is looked up with, cut to ≤ 2 decimals (rule #21): 0.80999 → "80.99", 0.84 → "84", never "84.0". */
    val percentText: String? = complete?.percentage?.gradedPercentText()
    val gradeName: String? = complete?.grade?.namedGrade
    val isUnreadable: Boolean = status is StudentGradingStatus.Unreadable
}
