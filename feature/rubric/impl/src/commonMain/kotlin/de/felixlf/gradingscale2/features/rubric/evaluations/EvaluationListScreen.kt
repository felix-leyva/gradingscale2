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
import de.felixlf.gradingscale2.features.rubric.components.AdaptiveModal
import de.felixlf.gradingscale2.features.rubric.components.currentCriteriaTreeLayout
import de.felixlf.gradingscale2.features.rubric.components.rememberIsResumed
import de.felixlf.gradingscale2.utils.ObserveAsEvents
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel

/**
 * Thin stateful route: ViewModel, uiState, the create form's open flag (survives rotation) and the Created event.
 * Taps that navigate are guarded by the resumed state; Created is an async answer, so it is not.
 */
@Composable
internal fun EvaluationListScreen(
    rubricId: String,
    onBack: () -> Unit,
    onOpenEvaluation: (evaluationId: String) -> Unit,
    onStartGrading: (evaluationId: String, studentId: String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: EvaluationListViewModel = koinViewModel(key = rubricId),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val layout = currentCriteriaTreeLayout()
    val snackbarHostState = koinInject<SnackbarHostState>()
    val isResumed = rememberIsResumed()
    var isCreateFormOpen by rememberSaveable { mutableStateOf(false) }
    val currentOnOpenEvaluation by rememberUpdatedState(onOpenEvaluation)
    LaunchedEffect(rubricId) { viewModel.sendCommand(EvaluationListCommand.Load(rubricId)) }
    val events = remember(viewModel) { viewModel.eventFlow() }
    ObserveAsEvents(events) { event ->
        when (event) {
            is EvaluationListUIEvent.Created -> {
                isCreateFormOpen = false
                currentOnOpenEvaluation(event.evaluationId)
            }
        }
    }

    EvaluationListContent(
        uiState = uiState,
        layout = layout,
        snackbarHostState = snackbarHostState,
        onBack = dropUnlessResumed(block = onBack),
        onNewEvaluation = { isCreateFormOpen = true },
        onOpen = { item ->
            if (isResumed()) item.firstStudentId?.let { onStartGrading(item.id, it) } ?: onOpenEvaluation(item.id)
        },
        onEdit = { evaluationId -> if (isResumed()) onOpenEvaluation(evaluationId) },
        modifier = modifier,
    )
    if (isCreateFormOpen) {
        AdaptiveModal(layout = layout, onDismissRequest = { isCreateFormOpen = false }) {
            EvaluationDetailsContent(
                mode = EvaluationDetailsMode.Create,
                initialName = "",
                initialGroupName = "",
                layout = layout,
                isBusy = uiState.isCreating,
                onSubmit = { name, groupName -> viewModel.sendCommand(EvaluationListCommand.Create(name, groupName)) },
                onCancel = { isCreateFormOpen = false },
            )
        }
    }
}
