package de.felixlf.gradingscale2.features.rubric.editor

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import de.felixlf.gradingscale2.features.rubric.components.PendingUndos
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * The scale-change snackbar on the app's single host, like CriteriaTreeUndoController: a new message replaces whatever
 * snackbar is showing (the board never queues them), one that is offered again waits for it. [clear] cancels ours. The
 * board clears it on any tree edit, on opening the scale sheet and on opening a descriptor, so the screen calls [clear]
 * there. No action when [show] gets no undo label (the previous scale no longer exists). [onEnded] is not called when only
 * the screen went away.
 */
@Stable
internal class ScaleUndoSnackbar(
    private val snackbarHostState: SnackbarHostState,
    private val coroutineScope: CoroutineScope,
    private val onEnded: () -> Unit,
) {
    private var job: Job? = null

    /** [isOfferedAgain] = the screen came back, and the message that is showing can be of another screen. */
    fun show(isOfferedAgain: Boolean, resolveMessage: suspend () -> String, undoLabel: String?, onUndo: () -> Unit) {
        job?.cancel()
        if (!isOfferedAgain) snackbarHostState.currentSnackbarData?.dismiss()
        job = coroutineScope.launch {
            val result = snackbarHostState.showSnackbar(
                message = resolveMessage(),
                actionLabel = undoLabel,
                duration = SnackbarDuration.Long,
            )
            onEnded()
            if (result == SnackbarResult.ActionPerformed) onUndo()
        }
    }

    fun clear() {
        job?.cancel()
        job = null
        onEnded()
    }
}

@Composable
internal fun rememberScaleUndoSnackbar(snackbarHostState: SnackbarHostState, pending: PendingUndos): ScaleUndoSnackbar {
    val coroutineScope = rememberCoroutineScope()
    return remember(snackbarHostState, coroutineScope, pending) {
        ScaleUndoSnackbar(snackbarHostState, coroutineScope, onEnded = { pending.gradeScale = null })
    }
}
