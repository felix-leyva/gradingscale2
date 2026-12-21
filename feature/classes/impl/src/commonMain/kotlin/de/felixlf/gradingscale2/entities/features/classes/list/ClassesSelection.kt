package de.felixlf.gradingscale2.entities.features.classes.list

/** What the desktop pane shows. The phone pushes routes instead, so it ignores the selection. */
internal sealed interface ClassesSelection {
    data class Class(val classId: String) : ClassesSelection

    data object AllStudents : ClassesSelection
}
