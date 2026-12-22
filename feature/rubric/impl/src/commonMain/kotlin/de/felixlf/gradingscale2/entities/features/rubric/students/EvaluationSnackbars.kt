package de.felixlf.gradingscale2.entities.features.rubric.students

import de.felixlf.gradingscale2.entities.usecases.ShowSnackbarUseCase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource

/** The evaluation screen's fire-and-forget snackbar messages. */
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
}
