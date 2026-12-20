package de.felixlf.gradingscale2.entities.features.rubric.grading

internal data class GradeStudentUIState(
    val isLoading: Boolean,
    /** The evaluation was deleted → "This evaluation no longer exists." */
    val isMissing: Boolean = false,
    val evaluationName: String = "",
    /** null = the student is not (or no longer) in the evaluation, incl. an evaluation without students. */
    val studentName: String? = null,
) {
    val isEvaluationNameMissing: Boolean = evaluationName.isBlank()

    companion object {
        val Loading = GradeStudentUIState(isLoading = true)
    }
}
