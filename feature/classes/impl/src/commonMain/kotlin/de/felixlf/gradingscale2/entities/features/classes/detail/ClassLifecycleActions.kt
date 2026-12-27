package de.felixlf.gradingscale2.entities.features.classes.detail

import de.felixlf.gradingscale2.entities.features.classes.common.ClassesTexts
import de.felixlf.gradingscale2.entities.usecases.ShowTextSnackbarUseCase
import de.felixlf.gradingscale2.entities.usecases.classes.SetClassArchivedUseCase

/**
 * Archive / Restore with its Undo snackbar; classes are not deleted (#269). Scope-free like ClassMemberActions; the Undo
 * runs on the snackbar's app-lived scope because archiving closes the phone screen that started it.
 */
internal class ClassLifecycleActions(
    private val setClassArchived: SetClassArchivedUseCase,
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

    private suspend fun undoArchive(classId: String, archived: Boolean) {
        if (setClassArchived(classId, !archived).isNone()) showTextSnackbar(texts.undoFailed, null)
    }
}
