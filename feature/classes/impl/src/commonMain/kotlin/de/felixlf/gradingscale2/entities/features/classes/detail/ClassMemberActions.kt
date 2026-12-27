package de.felixlf.gradingscale2.entities.features.classes.detail

import de.felixlf.gradingscale2.entities.features.classes.common.ClassesTexts
import de.felixlf.gradingscale2.entities.rubric.QuickAddAction
import de.felixlf.gradingscale2.entities.uimodel.UiText
import de.felixlf.gradingscale2.entities.usecases.ShowTextSnackbarUseCase
import de.felixlf.gradingscale2.entities.usecases.classes.AddClassMembersUseCase
import de.felixlf.gradingscale2.entities.usecases.classes.AddedClassMembers
import de.felixlf.gradingscale2.entities.usecases.classes.RemoveClassMemberError
import de.felixlf.gradingscale2.entities.usecases.classes.RemoveClassMemberUseCase
import de.felixlf.gradingscale2.entities.usecases.classes.RemovedClassMember
import de.felixlf.gradingscale2.entities.usecases.classes.RestoreClassMemberUseCase
import de.felixlf.gradingscale2.entities.usecases.classes.UndoAddClassMembersUseCase
import kotlinx.collections.immutable.ImmutableList

/**
 * Quick add and × remove with their Undo snackbars. Scope-free (called from the UIModel's scope); every Undo payload
 * comes from the use case result and runs on the snackbar's app-lived scope, so it works after the screen closed.
 */
internal class ClassMemberActions(
    private val addClassMembers: AddClassMembersUseCase,
    private val undoAddClassMembers: UndoAddClassMembersUseCase,
    private val removeClassMember: RemoveClassMemberUseCase,
    private val restoreClassMember: RestoreClassMemberUseCase,
    private val showTextSnackbar: ShowTextSnackbarUseCase,
    private val texts: ClassesTexts,
) {
    /**
     * AddExisting / AddNew write; Blank / AlreadyInClass do nothing (the hint already says why). false = nothing was
     * written. A failure shows nothing here: the caller collects the names for [reportNotAdded].
     */
    suspend fun add(classId: String, className: String, action: QuickAddAction): Boolean = when (action) {
        QuickAddAction.Blank, is QuickAddAction.AlreadyInClass -> false
        is QuickAddAction.AddExisting -> write(classId, listOf(action.student.student.id), emptyList(), { null }) { added ->
            texts.memberAdded(action.student.student.name, className, isNew = false).takeIf { added.count > 0 }
        }
        is QuickAddAction.AddNew -> write(classId, emptyList(), listOf(action.name), { null }) { added ->
            texts.memberAdded(action.name, className, isNew = true).takeIf { added.count > 0 }
        }
    }

    fun reportNotAdded(names: ImmutableList<String>, className: String) =
        showTextSnackbar(texts.namesNotAdded(names, className), null)

    /**
     * Both tabs of Add students: one AddClassMembers write (existing ids + new names), then "N students added to 9b."
     * with Undo when count > 0; Some(empty) (all joined meanwhile) → true, no snackbar. On None it returns false and
     * shows saveFailed only if [isWindowClosed] is true when the failure arrives: an open window shows the error inline
     * (OQ-6 A), and a snackbar would sit under its scrim.
     */
    suspend fun addMany(
        classId: String,
        className: String,
        studentIds: List<String>,
        newNames: List<String>,
        isWindowClosed: () -> Boolean,
    ): Boolean = write(classId, studentIds, newNames, { texts.saveFailed.takeIf { isWindowClosed() } }) { added ->
        texts.studentsAdded(added.count, className).takeIf { added.count > 0 }
    }

    /** No confirmation (spec §5.4): grades stay, and Undo restores the membership. Already gone → nothing, failed → said. */
    suspend fun remove(classId: String, className: String, studentId: String, studentName: String, keepsGrades: Boolean) {
        removeClassMember(classId, studentId).fold(
            ifLeft = ::report,
            ifRight = { removed ->
                showTextSnackbar(texts.memberRemoved(studentName, className, keepsGrades)) { undoRemove(removed) }
            },
        )
    }

    private fun report(error: RemoveClassMemberError) = when (error) {
        RemoveClassMemberError.NotMember -> Unit
        RemoveClassMemberError.Failed -> showTextSnackbar(texts.saveFailed, null)
    }

    /**
     * Some(empty) means someone else added them first: it counts as added, but there is nothing to undo. [failureMessage]
     * is read when the failure arrives (null = no snackbar).
     */
    private suspend fun write(
        classId: String,
        studentIds: List<String>,
        newNames: List<String>,
        failureMessage: () -> UiText?,
        message: (AddedClassMembers) -> UiText?,
    ): Boolean = addClassMembers(classId, studentIds, newNames).fold(
        ifEmpty = {
            failureMessage()?.let { showTextSnackbar(it, null) }
            false
        },
        ifSome = { added ->
            message(added)?.let { text -> showTextSnackbar(text) { undoAdd(added) } }
            true
        },
    )

    private suspend fun undoAdd(added: AddedClassMembers) {
        if (undoAddClassMembers(added).isNone()) showTextSnackbar(texts.undoFailed, null)
    }

    private suspend fun undoRemove(removed: RemovedClassMember) {
        if (restoreClassMember(removed).isNone()) showTextSnackbar(texts.undoFailed, null)
    }
}
