package de.felixlf.gradingscale2.entities.features.rubric.editor

import de.felixlf.gradingscale2.entities.models.rubric.CriterionGrade

/** Identity of one grade: one per evaluation, student and criterion, matching the store's insert-or-replace key. */
internal data class GradeKey(
    private val evaluationId: String,
    private val studentId: String,
    private val criterionId: String,
) {
    companion object {
        fun of(grade: CriterionGrade): GradeKey = GradeKey(grade.evaluationId, grade.studentId, grade.criterionId)
    }
}
