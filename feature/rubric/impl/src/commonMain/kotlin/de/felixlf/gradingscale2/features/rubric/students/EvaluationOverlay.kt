package de.felixlf.gradingscale2.features.rubric.students

/**
 * View-only state of the evaluation screen's modals, held by the stateful screen, never in UIState (EditorOverlay
 * precedent). One value at a time, so "Delete evaluation" in the details replaces them with its confirmation.
 */
internal sealed interface EvaluationOverlay {
    data object Details : EvaluationOverlay

    data object ConfirmDelete : EvaluationOverlay

    /** The window of the classes feature. */
    data object EditClass : EvaluationOverlay

    /** The window of the export feature. */
    data object Export : EvaluationOverlay
}
