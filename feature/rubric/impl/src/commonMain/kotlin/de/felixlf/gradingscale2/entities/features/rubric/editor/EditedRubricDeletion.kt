package de.felixlf.gradingscale2.entities.features.rubric.editor

import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_editor_rubric_delete_failed_snackbar
import de.felixlf.gradingscale2.core.ui.resources.rubric_editor_rubric_deleted_snackbar
import de.felixlf.gradingscale2.entities.models.rubric.DeleteRubricError
import de.felixlf.gradingscale2.entities.usecases.rubric.DeleteRubricUseCase
import org.jetbrains.compose.resources.StringResource

/** Deletes the rubric of the open editor (#399) through its [saver], because a save after that would bring it back. */
internal class EditedRubricDeletion(
    private val deleteRubric: DeleteRubricUseCase,
    private val saver: RubricAutoSaver,
    private val showMessage: (StringResource) -> Unit,
    private val send: suspend (EditRubricUIEvent) -> Unit,
) {
    /** True = gone: the caller leaves the session busy, as after Back. */
    suspend fun run(rubricId: String): Boolean = saver.endWith { deleteRubric(rubricId) }
        .onLeft { tell(it) }
        .onRight {
            showMessage(Res.string.rubric_editor_rubric_deleted_snackbar)
            send(EditRubricUIEvent.Closed)
        }
        .isRight()

    private suspend fun tell(error: DeleteRubricError) = when (error) {
        is DeleteRubricError.UsedByEvaluations -> send(EditRubricUIEvent.RubricDeletionRefused(error.evaluationCount))
        DeleteRubricError.WriteFailed -> {
            // First the event, which closes the window: the message would lie under it.
            send(EditRubricUIEvent.RubricDeletionFailed)
            showMessage(Res.string.rubric_editor_rubric_delete_failed_snackbar)
        }
    }
}
