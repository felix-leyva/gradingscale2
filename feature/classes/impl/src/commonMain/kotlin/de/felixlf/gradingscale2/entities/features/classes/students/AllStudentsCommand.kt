package de.felixlf.gradingscale2.entities.features.classes.students

internal sealed interface AllStudentsCommand {
    /** The UIModel owns the query; the search field mirrors it, so an echo equal to the current query is ignored. */
    data class Search(val query: String) : AllStudentsCommand

    /** null closes the phone sheet / empties the desktop panel. */
    data class Select(val studentId: String?) : AllStudentsCommand

    data class EditName(val name: String) : AllStudentsCommand

    data class RemoveFromClass(val classId: String) : AllStudentsCommand

    data class AddToClass(val classId: String) : AllStudentsCommand

    /** First tap: asks DeleteStudentUseCase with 0; a graded student turns into SelectedStudentState.deleteConfirmation. */
    data object Delete : AllStudentsCommand

    data object ConfirmDelete : AllStudentsCommand

    data object CancelDelete : AllStudentsCommand
}
