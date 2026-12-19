package de.felixlf.gradingscale2.features.rubric.weights

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.felixlf.gradingscale2.entities.features.rubric.weights.WeightsEditorCommand
import de.felixlf.gradingscale2.entities.features.rubric.weights.WeightsEditorReducer
import de.felixlf.gradingscale2.entities.features.rubric.weights.WeightsEditorUIEvent
import de.felixlf.gradingscale2.entities.features.rubric.weights.WeightsEditorUIModel
import de.felixlf.gradingscale2.entities.features.rubric.weights.WeightsEditorUIState
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.features.rubric.components.CriteriaTreeLayout
import de.felixlf.gradingscale2.features.rubric.components.WeightEditRequest
import de.felixlf.gradingscale2.features.rubric.components.currentCriteriaTreeLayout
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.FormFactorPreviews
import de.felixlf.gradingscale2.utils.ObserveAsEvents
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.cancel
import org.koin.compose.koinInject

/**
 * Stateful adaptive container hosting a Phone ModalBottomSheet or Desktop Dialog.
 *
 * Lifecycle contract:
 * - Resolves a fresh `factory`-scoped [WeightsEditorUIModel] (cancelling `uiModel.scope` in
 *   `DisposableEffect(uiModel)` on `onDispose` so debounce timers and `stateIn` collection never leak).
 * - Dispatches [WeightsEditorCommand.Open] inside `LaunchedEffect(criteria, request, inUseWarning)`
 *   and suppresses rendering until `uiState.isInitialized` is `true` (avoiding a 1-frame empty flash).
 * - Collects `uiModel.eventFlow()` via [ObserveAsEvents] to invoke [onApply] or [onDismiss].
 */
@Composable
internal fun WeightsEditorModal(
    criteria: PersistentList<Criterion>,
    request: WeightEditRequest,
    onApply: (PersistentList<Criterion>) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    inUseWarning: String? = null,
    uiModel: WeightsEditorUIModel = koinInject(),
) {
    val layout = currentCriteriaTreeLayout()
    val uiState by uiModel.uiState.collectAsStateWithLifecycle()

    DisposableEffect(uiModel) {
        onDispose {
            uiModel.scope.cancel()
        }
    }

    LaunchedEffect(criteria, request, inUseWarning) {
        uiModel.sendCommand(
            WeightsEditorCommand.Open(
                criteria = criteria,
                request = request,
                inUseWarning = inUseWarning,
            ),
        )
    }

    val eventFlow = remember(uiModel) { uiModel.eventFlow() }
    ObserveAsEvents(flow = eventFlow, key1 = uiModel) { event ->
        when (event) {
            is WeightsEditorUIEvent.ApplyCriteria -> onApply(event.updatedCriteria)
            WeightsEditorUIEvent.Dismiss -> onDismiss()
        }
    }

    if (!uiState.isInitialized) return

    WeightsEditorModalContent(
        uiState = uiState,
        layout = layout,
        onCommand = uiModel::sendCommand,
        modifier = modifier,
    )
}

/**
 * Stateless adaptive container selecting ModalBottomSheet on Phone and Dialog on Desktop
 * so form-factor previews and state matrices render without Koin or lifecycle locals.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun WeightsEditorModalContent(
    uiState: WeightsEditorUIState,
    layout: CriteriaTreeLayout,
    onCommand: (WeightsEditorCommand) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    when (layout) {
        CriteriaTreeLayout.Phone -> {
            val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            ModalBottomSheet(
                onDismissRequest = { onCommand(WeightsEditorCommand.Cancel) },
                sheetState = sheetState,
                containerColor = colorScheme.surfaceContainer,
                dragHandle = { BottomSheetDefaults.DragHandle(color = colorScheme.outline) },
                modifier = modifier,
            ) {
                WeightsEditorBody(
                    uiState = uiState,
                    layout = CriteriaTreeLayout.Phone,
                    onCommand = onCommand,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 16.dp),
                )
            }
        }

        CriteriaTreeLayout.Desktop -> {
            Dialog(
                onDismissRequest = { onCommand(WeightsEditorCommand.Cancel) },
                properties = DialogProperties(usePlatformDefaultWidth = false),
            ) {
                Surface(
                    modifier = modifier
                        .padding(24.dp)
                        .widthIn(min = 560.dp, max = 780.dp)
                        .heightIn(max = 920.dp),
                    shape = RoundedCornerShape(28.dp),
                    color = colorScheme.surfaceContainer,
                    tonalElevation = 6.dp,
                ) {
                    WeightsEditorBody(
                        uiState = uiState,
                        layout = CriteriaTreeLayout.Desktop,
                        onCommand = onCommand,
                        modifier = Modifier.padding(24.dp),
                    )
                }
            }
        }
    }
}

@FormFactorPreviews
@Composable
private fun WeightsEditorModalContentLightPreview() = AppTheme(darkTheme = false) {
    val layout = currentCriteriaTreeLayout()
    val state = WeightsEditorReducer.toUIState(
        WeightsEditorReducer.createInitialDraft(
            criteria = persistentListOf(
                Criterion(id = "vocab", name = "Vocabulary", weight = 0.30),
                Criterion(id = "grammar", name = "Grammar", weight = 0.40),
                Criterion(id = "exec", name = "Execution", weight = 0.30),
            ),
            request = WeightEditRequest.MainCriteria(criterionId = "grammar", focusedIndex = 1),
            inUseWarning = null,
        ),
    )
    WeightsEditorModalContent(uiState = state, layout = layout)
}

@FormFactorPreviews
@Composable
private fun WeightsEditorModalContentDarkPreview() = AppTheme(darkTheme = true) {
    val layout = currentCriteriaTreeLayout()
    val state = WeightsEditorReducer.toUIState(
        WeightsEditorReducer.createInitialDraft(
            criteria = persistentListOf(
                Criterion(id = "vocab", name = "Vocabulary", weight = 0.30),
                Criterion(id = "grammar", name = "Grammar", weight = 0.40),
                Criterion(id = "exec", name = "Execution", weight = 0.30),
            ),
            request = WeightEditRequest.MainCriteria(criterionId = "grammar", focusedIndex = 1),
            inUseWarning = "Evaluations exist for this rubric.",
        ),
    )
    WeightsEditorModalContent(uiState = state, layout = layout)
}
