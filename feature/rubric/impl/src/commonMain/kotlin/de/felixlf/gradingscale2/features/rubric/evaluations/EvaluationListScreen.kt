package de.felixlf.gradingscale2.features.rubric.evaluations

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.dropUnlessResumed
import de.felixlf.gradingscale2.entities.features.rubric.evaluations.EvaluationListCommand
import de.felixlf.gradingscale2.entities.features.rubric.evaluations.EvaluationListUIEvent
import de.felixlf.gradingscale2.features.rubric.components.currentCriteriaTreeLayout
import de.felixlf.gradingscale2.uicomponents.adaptive.rememberIsResumed
import de.felixlf.gradingscale2.utils.ObserveAsEvents
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel

/**
 * Thin stateful route: ViewModel, uiState, the open "New evaluation" window (survives rotation) and the Created event.
 * Taps that navigate are guarded by the resumed state; Created is an async answer, so it is not.
 */
@Composable
internal fun EvaluationListScreen(
    rubricId: String,
    onBack: () -> Unit,
    onOpenEvaluation: (evaluationId: String) -> Unit,
    onStartGrading: (evaluationId: String, studentId: String) -> Unit,
    newClassWindow: @Composable (onCreated: (classId: String) -> Unit, onDismiss: () -> Unit) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: EvaluationListViewModel = koinViewModel(key = rubricId),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val layout = currentCriteriaTreeLayout()
    val snackbarHostState = koinInject<SnackbarHostState>()
    val isResumed = rememberIsResumed()
    var overlay by rememberSaveable { mutableStateOf<NewEvaluationOverlay?>(null) }
    val currentOnOpenEvaluation by rememberUpdatedState(onOpenEvaluation)
    val currentOnStartGrading by rememberUpdatedState(onStartGrading)
    LaunchedEffect(rubricId) { viewModel.sendCommand(EvaluationListCommand.Load(rubricId)) }
    val events = remember(viewModel) { viewModel.eventFlow() }
    ObserveAsEvents(events) { event ->
        when (event) {
            is EvaluationListUIEvent.Created -> {
                overlay = null
                event.firstStudentId?.let { currentOnStartGrading(event.evaluationId, it) } ?: currentOnOpenEvaluation(event.evaluationId)
            }
        }
    }

    EvaluationListContent(
        uiState = uiState,
        layout = layout,
        snackbarHostState = snackbarHostState,
        onBack = dropUnlessResumed(block = onBack),
        // Only from closed: a dismissed New class window may still wait for its running create.
        onNewEvaluation = { if (overlay == null) overlay = NewEvaluationOverlay.Form },
        onOpen = { item ->
            if (isResumed()) item.firstStudentId?.let { onStartGrading(item.id, it) } ?: onOpenEvaluation(item.id)
        },
        onEdit = { evaluationId -> if (isResumed()) onOpenEvaluation(evaluationId) },
        modifier = modifier,
    )
    overlay?.let { openOverlay ->
        NewEvaluationOverlayHost(
            overlay = openOverlay,
            uiState = uiState,
            layout = layout,
            onOverlayChange = { overlay = it },
            onStartGrading = { name, classId -> viewModel.sendCommand(EvaluationListCommand.Create(name, classId)) },
            newClassWindow = newClassWindow,
        )
    }
}
