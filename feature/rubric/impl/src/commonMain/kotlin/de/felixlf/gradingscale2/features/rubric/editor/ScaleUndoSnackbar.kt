package de.felixlf.gradingscale2.features.rubric.editor

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * The scale-change snackbar on the app's single host, like CriteriaTreeUndoController: [show] replaces whatever
 * snackbar is showing (the board never queues them), [clear] cancels it. The board clears it on any tree edit, on
 * opening the scale sheet and on opening a descriptor, so the screen calls [clear] there. No action when [show] gets no
 * undo label (the previous scale no longer exists).
 */
@Stable
internal class ScaleUndoSnackbar(
    private val snackbarHostState: SnackbarHostState,
    private val coroutineScope: CoroutineScope,
) {
    private var job: Job? = null

    fun show(resolveMessage: suspend () -> String, undoLabel: String?, onUndo: () -> Unit) {
        job?.cancel()
        snackbarHostState.currentSnackbarData?.dismiss()
        job = coroutineScope.launch {
            val result = snackbarHostState.showSnackbar(
                message = resolveMessage(),
                actionLabel = undoLabel,
                duration = SnackbarDuration.Long,
            )
            if (result == SnackbarResult.ActionPerformed) onUndo()
        }
    }

    fun clear() {
        job?.cancel()
        job = null
    }
}

@Composable
internal fun rememberScaleUndoSnackbar(snackbarHostState: SnackbarHostState): ScaleUndoSnackbar {
    val coroutineScope = rememberCoroutineScope()
    return remember(snackbarHostState, coroutineScope) { ScaleUndoSnackbar(snackbarHostState, coroutineScope) }
}
