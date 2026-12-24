package de.felixlf.gradingscale2.entities.features.rubric.evaluations

import de.felixlf.gradingscale2.entities.features.rubric.students.NextStudent

internal data class EvaluationListItem(
    val id: String,
    val name: String,
    val className: String,
    /** null = the rubric is gone. */
    val rubricName: String?,
    val group: EvaluationGroup,
    val studentCount: Int,
    /** null = results unknown (the rubric's scale is gone): the row then shows the student count only. */
    val doneCount: Int?,
    /** null = no button: all are done, nobody is there, or the results are unknown and nobody can be graded. */
    val nextStudent: NextStudent?,
) {
    val isNameMissing: Boolean = name.isBlank()
}
