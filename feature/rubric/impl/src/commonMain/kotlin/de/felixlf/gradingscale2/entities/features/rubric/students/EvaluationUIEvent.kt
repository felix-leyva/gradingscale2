package de.felixlf.gradingscale2.entities.features.rubric.students

internal sealed interface EvaluationUIEvent {
    /** Delete succeeded: the route pops; the "Evaluation deleted." snackbar is already started. */
    data object Deleted : EvaluationUIEvent

    /** Delete failed: the route closes the confirmation so the "Couldn't delete" snackbar is visible. */
    data object DeleteFailed : EvaluationUIEvent

    /** The fresh re-read found grades for a student whose row still said "Not started": the route opens the confirmation. */
    data class ConfirmRemoval(val studentId: String) : EvaluationUIEvent
}
