package de.felixlf.gradingscale2.features.rubric.editor

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.sync_changes_ok
import de.felixlf.gradingscale2.entities.features.rubric.editor.OtherDeviceNote
import de.felixlf.gradingscale2.features.rubric.components.PendingUndos
import de.felixlf.gradingscale2.uicomponents.adaptive.IconSnackbarVisuals
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString

/**
 * The quiet note of screens v1 08 and v2 17. It never replaces another message: that can be an Undo, so it waits. A second
 * change before the first note was read makes one note of both. [pending] outlives a tab change, the snackbar does not.
 */
@Stable
internal class OtherDeviceNoteSnackbar(
    private val snackbarHostState: SnackbarHostState,
    private val coroutineScope: CoroutineScope,
    private val pending: PendingUndos,
    private val onConfirm: (OtherDeviceNote) -> Unit,
) {
    private var job: Job? = null

    fun add(note: OtherDeviceNote) {
        pending.note = pending.note?.plus(note) ?: note
        offer()
    }

    /** Also for the screen that comes back. When it goes away, the job is cancelled while it waits, and the note stays pending. */
    fun offer() {
        val note = pending.note ?: return
        job?.cancel()
        job = coroutineScope.launch {
            val result = snackbarHostState.showSnackbar(
                IconSnackbarVisuals(
                    message = otherDeviceNoteText(note),
                    icon = Icons.Rounded.Sync,
                    actionLabel = getString(Res.string.sync_changes_ok),
                    duration = SnackbarDuration.Long,
                ),
            )
            if (pending.note === note) pending.note = null
            if (result == SnackbarResult.ActionPerformed) onConfirm(note)
        }
    }
}

@Composable
internal fun rememberOtherDeviceNoteSnackbar(
    snackbarHostState: SnackbarHostState,
    pending: PendingUndos,
    onConfirm: (OtherDeviceNote) -> Unit,
): OtherDeviceNoteSnackbar {
    val coroutineScope = rememberCoroutineScope()
    val currentOnConfirm by rememberUpdatedState(onConfirm)
    return remember(snackbarHostState, coroutineScope, pending) {
        OtherDeviceNoteSnackbar(snackbarHostState, coroutineScope, pending, onConfirm = { currentOnConfirm(it) })
    }
}
