package de.felixlf.gradingscale2.entities.features.classes.addstudents

/** Everything the Add students window sends; nested in ClassCommand.AddStudents so the window takes one callback. */
internal sealed interface AddStudentsCommand {
    /** Opens the window with the class's current draft (OQ-3 A: a closed window keeps its draft). */
    data object Open : AddStudentsCommand

    /** ×, Cancel, scrim, Back, Esc. Ignored while nothing is open; a running add still finishes. */
    data object Close : AddStudentsCommand

    data class SelectTab(val tab: AddStudentsTab) : AddStudentsCommand

    data class EditPaste(val text: String) : AddStudentsCommand

    /**
     * "Different person?" on an Existing row and "Same person" on a New row that has a free namesake. Carries the row's
     * [name] so a tap that raced with an edit (index now holds another line) is ignored instead of flipping the wrong row.
     */
    data class ToggleDifferentPerson(val rowIndex: Int, val name: String) : AddStudentsCommand

    data class Search(val query: String) : AddStudentsCommand

    /** null = "All classes". */
    data class Filter(val classId: String?) : AddStudentsCommand

    data class TogglePick(val studentId: String) : AddStudentsCommand

    /** "Select all from 9a (n)": picks every visible candidate, or unpicks them when all are already picked (canvas). */
    data object ToggleSelectAll : AddStudentsCommand

    data object Confirm : AddStudentsCommand
}
