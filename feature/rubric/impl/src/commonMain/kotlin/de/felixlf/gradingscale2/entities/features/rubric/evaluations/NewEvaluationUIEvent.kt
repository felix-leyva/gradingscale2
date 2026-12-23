package de.felixlf.gradingscale2.entities.features.rubric.evaluations

internal sealed interface NewEvaluationUIEvent {
    /**
     * Closes the form and opens grading at [firstStudentId], the next student of the new evaluation. null = the class has
     * no students (or the new evaluation could not be read in time): the evaluation itself is opened. A failed create
     * keeps the form open (snackbar).
     */
    data class Created(val evaluationId: String, val classId: String, val firstStudentId: String?) : NewEvaluationUIEvent
}
