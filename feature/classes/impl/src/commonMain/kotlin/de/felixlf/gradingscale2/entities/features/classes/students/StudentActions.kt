package de.felixlf.gradingscale2.entities.features.classes.students

import de.felixlf.gradingscale2.entities.features.classes.common.ClassesTexts
import de.felixlf.gradingscale2.entities.models.rubric.DeletedStudent
import de.felixlf.gradingscale2.entities.usecases.ShowTextSnackbarUseCase
import de.felixlf.gradingscale2.entities.usecases.classes.AddClassMembersUseCase
import de.felixlf.gradingscale2.entities.usecases.classes.AddedClassMembers
import de.felixlf.gradingscale2.entities.usecases.classes.DeleteStudentError
import de.felixlf.gradingscale2.entities.usecases.classes.DeleteStudentUseCase
import de.felixlf.gradingscale2.entities.usecases.classes.RemoveClassMemberError
import de.felixlf.gradingscale2.entities.usecases.classes.RemoveClassMemberUseCase
import de.felixlf.gradingscale2.entities.usecases.classes.RemovedClassMember
import de.felixlf.gradingscale2.entities.usecases.classes.RestoreClassMemberUseCase
import de.felixlf.gradingscale2.entities.usecases.classes.RestoreStudentUseCase
import de.felixlf.gradingscale2.entities.usecases.classes.UndoAddClassMembersUseCase

/**
 * The student's class chips and Delete student, with their Undo snackbars. Scope-free like the class collaborators
 * (called from the UIModel's scope); every Undo payload comes from the use case result and runs on the snackbar's
 * app-lived scope, so it still works after the sheet closed or the student was deleted.
 */
internal class StudentActions(
    private val removeClassMember: RemoveClassMemberUseCase,
    private val restoreClassMember: RestoreClassMemberUseCase,
    private val addClassMembers: AddClassMembersUseCase,
    private val undoAddClassMembers: UndoAddClassMembersUseCase,
    private val deleteStudent: DeleteStudentUseCase,
    private val restoreStudent: RestoreStudentUseCase,
    private val showTextSnackbar: ShowTextSnackbarUseCase,
    private val texts: ClassesTexts,
) {
    /** A chip's ×: no confirmation (grades stay, spec §5.4). Already gone → nothing, failed → said. */
    suspend fun removeFromClass(studentId: String, studentName: String, classId: String, className: String) {
        removeClassMember(classId, studentId).fold(
            ifLeft = ::report,
            ifRight = { removed ->
                showTextSnackbar(texts.studentRemovedFrom(studentName, className)) { undoRemove(removed) }
            },
        )
    }

    private fun report(error: RemoveClassMemberError) = when (error) {
        RemoveClassMemberError.NotMember -> Unit
        RemoveClassMemberError.Failed -> showTextSnackbar(texts.saveFailed, null)
    }

    /** "Add to a class"; Some(empty) (already a member, e.g. a double tap) → nothing to say or undo. */
    suspend fun addToClass(studentId: String, studentName: String, classId: String, className: String) {
        addClassMembers(classId, listOf(studentId), emptyList()).fold(
            ifEmpty = { showTextSnackbar(texts.saveFailed, null) },
            ifSome = { added ->
                if (added.count > 0) showTextSnackbar(texts.studentAddedTo(studentName, className)) { undoAdd(added) }
            },
        )
    }

    /** Call with 0 first, then with the confirmed count (spec §7); grades are never deleted unconfirmed. */
    suspend fun delete(studentId: String, studentName: String, confirmedGradedEvaluations: Int): DeleteOutcome =
        deleteStudent(studentId, confirmedGradedEvaluations).fold(
            ifLeft = { outcomeOf(it) },
            ifRight = { deleted ->
                showTextSnackbar(texts.studentDeleted(studentName)) { undoDelete(deleted) }
                DeleteOutcome.Deleted
            },
        )

    private suspend fun outcomeOf(error: DeleteStudentError): DeleteOutcome = when (error) {
        DeleteStudentError.NotFound -> DeleteOutcome.Gone
        is DeleteStudentError.NeedsConfirmation -> DeleteOutcome.NeedsConfirmation(error.gradedEvaluationCount)
        DeleteStudentError.WriteFailed -> {
            showTextSnackbar(texts.deleteStudentFailed, null)
            DeleteOutcome.Failed
        }
    }

    private suspend fun undoRemove(removed: RemovedClassMember) {
        if (restoreClassMember(removed).isNone()) showTextSnackbar(texts.undoFailed, null)
    }

    private suspend fun undoAdd(added: AddedClassMembers) {
        if (undoAddClassMembers(added).isNone()) showTextSnackbar(texts.undoFailed, null)
    }

    private suspend fun undoDelete(deleted: DeletedStudent) {
        if (restoreStudent(deleted).isNone()) showTextSnackbar(texts.undoFailed, null)
    }
}
