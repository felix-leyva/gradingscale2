package de.felixlf.gradingscale2.entities.features.classes.detail

import de.felixlf.gradingscale2.entities.features.classes.addstudents.AddStudentsState
import de.felixlf.gradingscale2.entities.features.classes.common.CopySourceOption
import de.felixlf.gradingscale2.entities.features.classes.common.NameSaveStatus
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

internal data class ClassUIState(
    val isLoading: Boolean,
    /** The class no longer exists (deleted here or elsewhere): the phone shows a message, the desktop re-selects. */
    val isMissing: Boolean = false,
    val classId: String = "",
    /** The draft while editing, else the stored name: database echoes never overwrite what is being typed. */
    val name: String = "",
    val isArchived: Boolean = false,
    val saveStatus: NameSaveStatus = NameSaveStatus.Saved,
    val members: ImmutableList<ClassMemberItem> = persistentListOf(),
    val evaluations: ImmutableList<ClassEvaluationItem> = persistentListOf(),
    val quickAdd: QuickAddState = QuickAddState.Idle,
    val copySources: ImmutableList<CopySourceOption> = persistentListOf(),
    /** Archive / Delete / Create running. */
    val isBusy: Boolean = false,
    /** Null = the Add students window is closed. */
    val addStudents: AddStudentsState? = null,
) {
    val isNameMissing: Boolean = name.isBlank()
    val studentCount: Int = members.size
    val evaluationCount: Int = evaluations.size
    val isUsed: Boolean = evaluationCount > 0

    /** Spec §5.2: Delete only while no evaluation uses the class; the disabled row names the count instead. */
    val canDelete: Boolean = !isUsed && !isBusy

    /** "Copy to a new class" preselects the open class, even an archived one. */
    val copySelfSource: CopySourceOption? = copySources.firstOrNull { it.classId == classId }

    companion object {
        val Loading = ClassUIState(isLoading = true)
    }
}
