package de.felixlf.gradingscale2.features.rubric.students

/**
 * View-only state of the evaluation screen's menu and modals, held by the stateful screen, never in UIState
 * (EditorOverlay precedent). One value at a time, so choosing "Rename" in a row's menu closes the menu.
 */
internal sealed interface EvaluationOverlay {
    /** The ⋮ menu of one student row (Rename / Remove), anchored in that row. */
    data class StudentMenu(val studentId: String) : EvaluationOverlay

    data object Details : EvaluationOverlay

    data class RenameStudent(val studentId: String) : EvaluationOverlay

    data class ConfirmRemove(val studentId: String) : EvaluationOverlay

    data object Paste : EvaluationOverlay

    data object ConfirmDelete : EvaluationOverlay
}
