package de.felixlf.gradingscale2.entities.features.classes.common

import arrow.core.Option
import de.felixlf.gradingscale2.entities.usecases.ShowTextSnackbarUseCase
import de.felixlf.gradingscale2.entities.usecases.classes.CreateClassUseCase
import de.felixlf.gradingscale2.entities.usecases.classes.DeleteClassUseCase

/**
 * One create + Undo path for the list's "New class", the desktop "Copy to a new class" and the phone class screen's
 * copy, so every screen shows the same snackbar and Undo deletes the still-unused class. Scope-free: called from the
 * UIModel's scope; the Undo runs on the snackbar use case's app-lived scope, so it survives a closed screen.
 */
internal class ClassCreator(
    private val createClass: CreateClassUseCase,
    private val deleteClass: DeleteClassUseCase,
    private val showTextSnackbar: ShowTextSnackbarUseCase,
    private val texts: ClassesTexts,
) {
    /**
     * [copyFromClassId] goes to the use case as is, so a source deleted meanwhile fails there (None); [copySources] only
     * names the source in the snackbar. Some(new id) after the Undo snackbar was started, None after the failure one.
     * [announce] false leaves out the Undo snackbar: the caller shows the new class itself.
     */
    suspend fun create(
        name: String,
        copyFromClassId: String?,
        copySources: List<CopySourceOption>,
        announce: Boolean = true,
    ): Option<String> {
        val source = copyFromClassId?.let { id -> copySources.firstOrNull { it.classId == id } }
        return createClass(name, copyFromClassId)
            .onSome { newId -> if (announce) showTextSnackbar(texts.classCreated(name.trim(), source)) { undo(newId) } }
            .onNone { showTextSnackbar(texts.createFailed, null) }
    }

    private suspend fun undo(newId: String) {
        deleteClass(newId).onLeft { showTextSnackbar(texts.undoFailed, null) }
    }
}
