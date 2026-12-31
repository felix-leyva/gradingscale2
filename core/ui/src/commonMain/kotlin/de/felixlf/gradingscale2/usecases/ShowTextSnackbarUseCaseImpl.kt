package de.felixlf.gradingscale2.usecases

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_criteria_undo
import de.felixlf.gradingscale2.entities.uimodel.UiText
import de.felixlf.gradingscale2.entities.usecases.ShowTextSnackbarUseCase
import de.felixlf.gradingscale2.entities.util.DispatcherProvider
import de.felixlf.gradingscale2.uicomponents.uitext.uiTextOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

private val UNDO_LABEL: UiText = uiTextOf(Res.string.rubric_criteria_undo)

/**
 * Cancelling the previous job first closes the replacement race: a call still suspended in [UiTextResolver.resolve]
 * would otherwise show its snackbar after the newer one, and cancelling a job that is already showing removes its
 * snackbar. The Undo runs in its own launch, so a later replacement never cancels an Undo that is already running.
 *
 * Threading: [invoke] and [showLong] must be called on the main thread (a UIModel's scope runs on `immediate`), because the
 * cancel-and-replace of [previous] is a plain read-then-write on a `single`, not an atomic swap.
 */
internal class ShowTextSnackbarUseCaseImpl(
    private val snackbarHostState: SnackbarHostState,
    dispatcherProvider: DispatcherProvider,
    private val resolver: UiTextResolver,
) : ShowTextSnackbarUseCase {
    private val snackbarScope = CoroutineScope(SupervisorJob() + dispatcherProvider.immediate)
    private var previous: Job? = null

    override fun invoke(message: UiText, onUndo: (suspend () -> Unit)?) =
        replacePrevious(message, onUndo, if (onUndo == null) SnackbarDuration.Short else SnackbarDuration.Long)

    override fun showLong(message: UiText) = replacePrevious(message, onUndo = null, SnackbarDuration.Long)

    private fun replacePrevious(message: UiText, onUndo: (suspend () -> Unit)?, duration: SnackbarDuration) {
        previous?.cancel()
        previous = snackbarScope.launch {
            val text = resolver.resolve(message)
            val actionLabel = onUndo?.let { resolver.resolve(UNDO_LABEL) }
            snackbarHostState.currentSnackbarData?.dismiss()
            val result = snackbarHostState.showSnackbar(
                message = text,
                actionLabel = actionLabel,
                duration = duration,
            )
            if (result == SnackbarResult.ActionPerformed && onUndo != null) {
                snackbarScope.launch { onUndo() }
            }
        }
    }
}
