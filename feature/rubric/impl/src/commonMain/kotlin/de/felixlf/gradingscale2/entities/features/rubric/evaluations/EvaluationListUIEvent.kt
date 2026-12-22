package de.felixlf.gradingscale2.entities.features.rubric.evaluations

internal sealed interface EvaluationListUIEvent {
    /**
     * Closes the form and opens grading at [firstStudentId], picked by the same rule as the list rows. null = the class
     * has no students (or the new evaluation could not be read in time): the evaluation itself is opened. A failed
     * create keeps the form open (snackbar).
     */
    data class Created(val evaluationId: String, val firstStudentId: String?) : EvaluationListUIEvent
}
