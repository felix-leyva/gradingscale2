package de.felixlf.gradingscale2.entities.features.classes.list

import de.felixlf.gradingscale2.entities.features.classes.common.CopySourceOption
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

internal data class ClassesUIState(
    val isLoading: Boolean,
    /** Active classes A–Z (use-case order); archived ones collapse under "Archived (n)" (spec §5.2). */
    val activeClasses: ImmutableList<ClassCardItem> = persistentListOf(),
    val archivedClasses: ImmutableList<ClassCardItem> = persistentListOf(),
    /** "14 students in 3 classes": every stored student, also those in no class (§5.1). */
    val studentCount: Int = 0,
    /** Desktop pane, always resolved to something that exists (never a deleted class). */
    val selection: ClassesSelection = ClassesSelection.AllStudents,
    /** New class "Copy the students of": active A–Z, then archived. */
    val copySources: ImmutableList<CopySourceOption> = persistentListOf(),
    /** Create running: the button is disabled so a double tap cannot create twice. */
    val isCreating: Boolean = false,
) {
    val activeClassCount: Int = activeClasses.size
    val archivedCount: Int = archivedClasses.size
    val hasArchived: Boolean = archivedClasses.isNotEmpty()
    val hasNoClasses: Boolean = activeClasses.isEmpty() && archivedClasses.isEmpty()

    companion object {
        val Loading = ClassesUIState(isLoading = true)
    }
}
