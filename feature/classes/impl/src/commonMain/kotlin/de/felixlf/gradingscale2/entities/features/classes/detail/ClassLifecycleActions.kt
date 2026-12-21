package de.felixlf.gradingscale2.entities.features.classes.detail

import de.felixlf.gradingscale2.entities.features.classes.common.ClassesTexts
import de.felixlf.gradingscale2.entities.models.rubric.SchoolClass
import de.felixlf.gradingscale2.entities.usecases.ShowTextSnackbarUseCase
import de.felixlf.gradingscale2.entities.usecases.classes.DeleteClassUseCase
import de.felixlf.gradingscale2.entities.usecases.classes.RestoreClassUseCase
import de.felixlf.gradingscale2.entities.usecases.classes.SetClassArchivedUseCase

/**
 * Archive / Restore and Delete with their Undo snackbars. Scope-free like ClassMemberActions; the Undo runs on the
 * snackbar's app-lived scope because both actions close the phone screen that started them.
 */
internal class ClassLifecycleActions(
    private val setClassArchived: SetClassArchivedUseCase,
    private val deleteClass: DeleteClassUseCase,
    private val restoreClass: RestoreClassUseCase,
    private val showTextSnackbar: ShowTextSnackbarUseCase,
    private val texts: ClassesTexts,
) {
    /** true = written (Undo snackbar shown); Undo is the same call with the opposite flag. */
    suspend fun setArchived(classId: String, className: String, archived: Boolean): Boolean =
        setClassArchived(classId, archived).fold(
            ifEmpty = {
                showTextSnackbar(texts.saveFailed, null)
                false
            },
            ifSome = {
                val message = if (archived) texts.classArchived(className) else texts.classRestored(className)
                showTextSnackbar(message) { undoArchive(classId, archived) }
                true
            },
        )

    /** true = deleted (Undo restores the snapshot); a Left (e.g. an evaluation started meanwhile) → failure snackbar. */
    suspend fun delete(classId: String, className: String): Boolean = deleteClass(classId).fold(
        ifLeft = {
            showTextSnackbar(texts.deleteClassFailed, null)
            false
        },
        ifRight = { snapshot ->
            showTextSnackbar(texts.classDeleted(className)) { undoDelete(snapshot) }
            true
        },
    )

    private suspend fun undoArchive(classId: String, archived: Boolean) {
        if (setClassArchived(classId, !archived).isNone()) showTextSnackbar(texts.undoFailed, null)
    }

    private suspend fun undoDelete(snapshot: SchoolClass) {
        if (restoreClass(snapshot).isNone()) showTextSnackbar(texts.undoFailed, null)
    }
}
