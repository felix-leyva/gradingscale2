package de.felixlf.gradingscale2.entities.features.rubric.students

import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_criteria_undo
import de.felixlf.gradingscale2.core.ui.resources.rubric_students_removed_snackbar
import de.felixlf.gradingscale2.entities.usecases.ShowSnackbarUseCase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource

/** The evaluation screen's two snackbar shapes: fire-and-forget messages and the removal's Undo. */
internal class EvaluationSnackbars(
    private val scope: CoroutineScope,
    private val showSnackbar: ShowSnackbarUseCase,
) {
    /** UNDISPATCHED: the use case hands the message to its app-lived scope before this call returns. */
    fun show(message: StringResource) {
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            showSnackbar(message = message, actionLabel = null, duration = ShowSnackbarUseCase.SnackbarDuration.Short)
        }
    }

    /** Suspends while the "Student removed." snackbar is shown; true = the teacher tapped Undo. */
    suspend fun showUndo(): Boolean = showSnackbar(
        message = Res.string.rubric_students_removed_snackbar,
        actionLabel = Res.string.rubric_criteria_undo,
        duration = ShowSnackbarUseCase.SnackbarDuration.Short,
    ) == ShowSnackbarUseCase.SnackbarResult.ActionPerformed
}
