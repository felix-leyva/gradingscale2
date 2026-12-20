package de.felixlf.gradingscale2.entities.features.rubric.evaluations

internal sealed interface EvaluationListUIEvent {
    /** Closes the create sheet/dialog and opens the new evaluation; a failure keeps the sheet open (snackbar). */
    data class Created(val evaluationId: String) : EvaluationListUIEvent
}
