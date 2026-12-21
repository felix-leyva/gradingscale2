package de.felixlf.gradingscale2.entities.features.classes.students

/** What one DeleteStudentUseCase call meant for the screen; the snackbars are already shown by StudentActions. */
internal sealed interface DeleteOutcome {
    /** Deleted (Undo snackbar shown): close the sheet / panel. */
    data object Deleted : DeleteOutcome

    /** Grades would be deleted: ask first (or again, with the new count, if grades were entered meanwhile). */
    data class NeedsConfirmation(val gradedEvaluationCount: Int) : DeleteOutcome

    /** The student no longer exists: close, nothing to say. */
    data object Gone : DeleteOutcome

    /** The write failed (failure snackbar shown): close the confirmation, keep the student open. */
    data object Failed : DeleteOutcome
}
