package de.felixlf.gradingscale2.entities.features.classes.detail

import de.felixlf.gradingscale2.entities.features.classes.addstudents.AddStudentsCommand

internal sealed interface ClassCommand {
    /** The route argument as a command (rubric pattern): the Koin constructor stays default-free; a new id resets drafts. */
    data class Load(val classId: String) : ClassCommand

    data class EditName(val name: String) : ClassCommand

    /** The UIModel owns the query; the field mirrors QuickAddState.query. */
    data class QuickAddQueryChanged(val query: String) : ClassCommand

    /** Enter / IME Done: the Enter rule on the UIModel's own query (no argument, no second source). */
    data object QuickAddSubmit : ClassCommand

    /** The last suggestion row "Add “So” as a new student"; nothing happens while the row is blocked. */
    data object QuickAddNew : ClassCommand

    data class AddSuggestion(val studentId: String) : ClassCommand

    data class RemoveMember(val studentId: String) : ClassCommand

    data class SetArchived(val archived: Boolean) : ClassCommand

    data object Delete : ClassCommand

    /** Phone "Copy to a new class" (the desktop routes it to the list's UIModel). */
    data class CreateClass(val name: String, val copyFromClassId: String?) : ClassCommand

    /** Everything the Add students window sends; nested so ClassCommand stays readable and the window takes one callback. */
    data class AddStudents(val command: AddStudentsCommand) : ClassCommand
}
