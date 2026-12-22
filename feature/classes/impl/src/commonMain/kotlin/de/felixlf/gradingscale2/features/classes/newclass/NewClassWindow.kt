package de.felixlf.gradingscale2.features.classes.newclass

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.felixlf.gradingscale2.entities.features.classes.list.ClassesCommand
import de.felixlf.gradingscale2.entities.features.classes.list.ClassesUIEvent
import de.felixlf.gradingscale2.features.classes.list.ClassesViewModel
import de.felixlf.gradingscale2.uicomponents.adaptive.currentAdaptiveLayout
import de.felixlf.gradingscale2.utils.ObserveAsEvents
import kotlinx.coroutines.flow.first
import org.koin.compose.viewmodel.koinViewModel

/** Constant, so each caller's nav entry holds at most one of these ViewModels, cleared when the entry is popped. */
private const val NEW_CLASS_WINDOW_KEY = "new-class-window"

/**
 * New class for other features: the Classes tab's create path and window, without its success snackbar.
 *
 * A dismiss hides the window at once (the phone sheet has already hidden itself) but is answered only when no create is
 * running. A class that was still being created is then reported instead of dropped: its event would otherwise stay
 * buffered in the ViewModel and answer the next New class. The ViewModel sends that event before it resets isCreating.
 * Exactly one of the two callbacks is called, once.
 */
@Composable
internal fun NewClassWindow(
    onCreated: (classId: String) -> Unit,
    onDismiss: () -> Unit,
    viewModel: ClassesViewModel = koinViewModel(key = NEW_CLASS_WINDOW_KEY),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var isDismissRequested by rememberSaveable { mutableStateOf(false) }
    val currentOnCreated by rememberUpdatedState(onCreated)
    val currentOnDismiss by rememberUpdatedState(onDismiss)
    var isAnswered by remember { mutableStateOf(false) }
    val answer: (ClassesUIEvent?) -> Unit = { event ->
        if (!isAnswered) {
            isAnswered = true
            when (event) {
                is ClassesUIEvent.ClassCreated -> currentOnCreated(event.classId)
                null -> currentOnDismiss()
            }
        }
    }
    val events = remember(viewModel) { viewModel.eventFlow() }
    ObserveAsEvents(events, onEvent = answer)
    LaunchedEffect(viewModel, isDismissRequested) {
        if (isDismissRequested) {
            viewModel.uiState.first { !it.isCreating }
            // An event already handed to ObserveAsEvents is no longer in the channel: let that collector answer first.
            withFrameNanos { }
            answer(viewModel.events.tryReceive().getOrNull())
        }
    }
    if (!isDismissRequested) {
        NewClassOverlayHost(
            layout = currentAdaptiveLayout(),
            sources = uiState.copySources,
            copyFromClassId = null,
            isCreating = uiState.isCreating,
            onCreate = { name, copyFromClassId ->
                viewModel.sendCommand(ClassesCommand.CreateClass(name, copyFromClassId, announce = false))
            },
            onDismiss = { isDismissRequested = true },
        )
    }
}
