package de.felixlf.gradingscale2.entities.features.rubric.evaluations

internal data class EvaluationListItem(
    val id: String,
    val name: String,
    val groupName: String,
    val studentCount: Int,
    /** null = results unknown (rubric's scale deleted): the row then shows the student count only. */
    val doneCount: Int?,
    /** First student in list order (OQ-8); null → the row opens the evaluation screen instead of grading. */
    val firstStudentId: String?,
) {
    val isNameMissing: Boolean = name.isBlank()
}
