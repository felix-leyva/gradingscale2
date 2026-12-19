package de.felixlf.gradingscale2.features.rubric.wizard

import androidx.compose.foundation.focusable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import de.felixlf.gradingscale2.entities.features.rubric.wizard.CreateRubricCommand
import de.felixlf.gradingscale2.entities.features.rubric.wizard.CreateRubricUIEvent
import de.felixlf.gradingscale2.entities.features.rubric.wizard.CreateRubricUIState
import de.felixlf.gradingscale2.entities.rubric.DescriptorCell
import de.felixlf.gradingscale2.features.rubric.components.currentCriteriaTreeLayout
import de.felixlf.gradingscale2.features.rubric.components.levels.rememberLevelDefaultNames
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

    ObserveAsEvents(viewModel.eventFlow()) { event ->
        when (event) {
            is CreateRubricUIEvent.FocusDescriptor -> pendingFocus = event.cell
            is CreateRubricUIEvent.RubricSaved -> currentOnRubricSaved(event.rubricId)
            CreateRubricUIEvent.Closed -> currentOnClose()
        }
    }

    // Composed inside the NavDisplay entry, i.e. after NavDisplay's own handler: the most recently added enabled
    // handler wins, so back never pops the wizard behind the reducer's back.
    NavigationBackHandler(
        state = rememberNavigationEventState(NavigationEventInfo.None),
        isBackEnabled = true,
        onBackCancelled = {},
        onBackCompleted = { viewModel.sendCommand(CreateRubricCommand.Back) },
    )

    MaterialiseLevelSuggestion(uiState = uiState, onCommand = viewModel::sendCommand)

    val rootFocus = remember { FocusRequester() }
    var hasFocusWithin by remember { mutableStateOf(false) }
    LaunchedEffect(uiState.step) {
        // Only so Esc works without clicking first; never steals focus from a field.
        if (!hasFocusWithin) rootFocus.requestFocus()
    }

    CreateRubricContent(
        uiState = uiState,
        layout = layout,
        overlay = overlay,
        onCommand = viewModel::sendCommand,
        onOverlayChange = { overlay = it },
        modifier = modifier
            // Consumed on KeyDown only, so the desktop's own Esc → back mapping (also KeyDown) never fires a second Back.
            .onPreviewKeyEvent { event ->
                val isEscapeDown = event.key == Key.Escape && event.type == KeyEventType.KeyDown
                if (isEscapeDown) {
                    if (overlay != null) overlay = null else viewModel.sendCommand(CreateRubricCommand.Back)
                }
                isEscapeDown
            }
            .onFocusChanged { hasFocusWithin = it.hasFocus }
            .focusRequester(rootFocus)
            .focusable(),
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
