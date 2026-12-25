package de.felixlf.gradingscale2.features.rubric.wizard

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.felixlf.gradingscale2.entities.features.rubric.wizard.CreateRubricCommand
import de.felixlf.gradingscale2.entities.features.rubric.wizard.CreateRubricUIEvent
import de.felixlf.gradingscale2.entities.features.rubric.wizard.CreateRubricUIState
import de.felixlf.gradingscale2.entities.rubric.DescriptorCell
import de.felixlf.gradingscale2.features.rubric.components.RouteBackHandler
import de.felixlf.gradingscale2.features.rubric.components.RouteRootFocus
import de.felixlf.gradingscale2.features.rubric.components.currentCriteriaTreeLayout
import de.felixlf.gradingscale2.features.rubric.components.levels.rememberLevelDefaultNames
import de.felixlf.gradingscale2.features.rubric.components.routeEscapeKey
import de.felixlf.gradingscale2.features.rubric.editor.ScaleUndoSnackbar
import de.felixlf.gradingscale2.features.rubric.weights.WeightsEditorModal
import de.felixlf.gradingscale2.utils.ObserveAsEvents
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel

/**
 * Stateful wizard route. Owns the view-only state (open overlay, pending descriptor focus), the always-enabled back
 * handler (system / predictive back → [CreateRubricCommand.Back], OQ-7) and Esc on desktop (closes an overlay first).
 */
@Composable
internal fun CreateRubricScreen(
    onClose: () -> Unit,
    onRubricSaved: (rubricId: String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: CreateRubricViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val layout = currentCriteriaTreeLayout()
    var overlay by remember { mutableStateOf<WizardOverlay?>(null) }
    var pendingFocus by remember { mutableStateOf<DescriptorCell?>(null) }
    val currentOnClose by rememberUpdatedState(onClose)
    val currentOnRubricSaved by rememberUpdatedState(onRubricSaved)

    val snackbarHostState = koinInject<SnackbarHostState>()
    val descriptorSnackbar = rememberDescriptorSnackbar(snackbarHostState)

    // One Flow per ViewModel, so ObserveAsEvents does not restart on every recomposition (EditRubricScreen pattern).
    val events = remember(viewModel) { viewModel.eventFlow() }
    ObserveAsEvents(events) { event ->
        when (event) {
            is CreateRubricUIEvent.FocusDescriptor -> pendingFocus = event.cell
            is CreateRubricUIEvent.DescriptorsMoved -> descriptorSnackbar.show(
                isOfferedAgain = false,
                resolveMessage = { wizardDescriptorMessage(event) },
                undoLabel = null,
                onUndo = {},
            )
            is CreateRubricUIEvent.RubricSaved -> currentOnRubricSaved(event.rubricId)
            CreateRubricUIEvent.Closed -> currentOnClose()
        }
    }

    // The message is about the scale and the levels as they were then, also when the next change says nothing.
    val onCommand: (CreateRubricCommand) -> Unit = { command ->
        if (command is CreateRubricCommand.SelectGradeScale || command is CreateRubricCommand.UpdateLevels) descriptorSnackbar.clear()
        viewModel.sendCommand(command)
    }

    RouteBackHandler(onBack = { viewModel.sendCommand(CreateRubricCommand.Back) })

    MaterialiseLevelSuggestion(uiState = uiState, onCommand = onCommand)

    val rootFocus = remember { FocusRequester() }
    var hasFocusWithin by remember { mutableStateOf(false) }
    RouteRootFocus(focusRequester = rootFocus, key = uiState.step, hasFocusWithin = { hasFocusWithin })

    CreateRubricContent(
        uiState = uiState,
        layout = layout,
        overlay = overlay,
        onCommand = onCommand,
        onOverlayChange = { overlay = it },
        modifier = modifier.routeEscapeKey(rootFocus, onFocusWithinChange = { hasFocusWithin = it }) {
            if (overlay != null) overlay = null else viewModel.sendCommand(CreateRubricCommand.Back)
        },
        focusRequest = pendingFocus,
        onFocusRequestHandled = { pendingFocus = null },
        snackbarHostState = snackbarHostState,
    )

    (overlay as? WizardOverlay.Weights)?.let { weights ->
        WeightsEditorModal(
            criteria = uiState.criteria,
            request = weights.request,
            onApply = { criteria ->
                viewModel.sendCommand(CreateRubricCommand.UpdateCriteria(criteria))
                overlay = null
            },
            onDismiss = { overlay = null },
        )
    }
}

/** The editor's scale message without Undo: the teacher is still on the field and can choose the old scale again. */
@Composable
private fun rememberDescriptorSnackbar(snackbarHostState: SnackbarHostState): ScaleUndoSnackbar {
    val coroutineScope = rememberCoroutineScope()
    return remember(snackbarHostState, coroutineScope) { ScaleUndoSnackbar(snackbarHostState, coroutineScope, onEnded = {}) }
}

/**
 * In every step, because a grade added in Grades List can make custom levels the default at any time. It carries localised
 * names, so the pure UIModel never needs strings. The draft is checked again: an edit may land before the effect runs.
 * While saving every command is ignored, so it runs again when a save has failed.
 */
@Composable
private fun MaterialiseLevelSuggestion(
    uiState: CreateRubricUIState,
    onCommand: (CreateRubricCommand) -> Unit,
) {
    val scale = uiState.gradeScale ?: return
    val names = rememberLevelDefaultNames()
    val currentDraft by rememberUpdatedState(uiState.levelsDraft)
    val needsSuggestion = uiState.levelsDraft.needsSuggestion(scale)
    LaunchedEffect(scale.id, needsSuggestion, uiState.isSaving) {
        if (currentDraft.needsSuggestion(scale)) {
            onCommand(CreateRubricCommand.UpdateLevels(currentDraft.withSuggestion(scale, names::presetLabel)))
        }
    }
}
