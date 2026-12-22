package de.felixlf.gradingscale2.features.rubric.wizard

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import de.felixlf.gradingscale2.features.rubric.weights.WeightsEditorModal
import de.felixlf.gradingscale2.utils.ObserveAsEvents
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

    // One Flow per ViewModel, so ObserveAsEvents does not restart on every recomposition (EditRubricScreen pattern).
    val events = remember(viewModel) { viewModel.eventFlow() }
    ObserveAsEvents(events) { event ->
        when (event) {
            is CreateRubricUIEvent.FocusDescriptor -> pendingFocus = event.cell
            is CreateRubricUIEvent.RubricSaved -> currentOnRubricSaved(event.rubricId)
            CreateRubricUIEvent.Closed -> currentOnClose()
        }
    }

    RouteBackHandler(onBack = { viewModel.sendCommand(CreateRubricCommand.Back) })

    MaterialiseLevelSuggestion(uiState = uiState, onCommand = viewModel::sendCommand)

    val rootFocus = remember { FocusRequester() }
    var hasFocusWithin by remember { mutableStateOf(false) }
    RouteRootFocus(focusRequester = rootFocus, key = uiState.step, hasFocusWithin = { hasFocusWithin })

    CreateRubricContent(
        uiState = uiState,
        layout = layout,
        overlay = overlay,
        onCommand = viewModel::sendCommand,
        onOverlayChange = { overlay = it },
        modifier = modifier.routeEscapeKey(rootFocus, onFocusWithinChange = { hasFocusWithin = it }) {
            if (overlay != null) overlay = null else viewModel.sendCommand(CreateRubricCommand.Back)
        },
        focusRequest = pendingFocus,
        onFocusRequestHandled = { pendingFocus = null },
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

@Composable
private fun MaterialiseLevelSuggestion(
    uiState: CreateRubricUIState,
    onCommand: (CreateRubricCommand) -> Unit,
) {
    val scale = uiState.gradeScale ?: return
    val names = rememberLevelDefaultNames()
    val currentDraft by rememberUpdatedState(uiState.levelsDraft)
    val needsSuggestion = uiState.levelsDraft.needsSuggestion(scale)
    LaunchedEffect(scale.id, needsSuggestion) {
        if (currentDraft.needsSuggestion(scale)) {
            onCommand(CreateRubricCommand.UpdateLevels(currentDraft.withSuggestion(scale, names::presetLabel)))
        }
    }
}
