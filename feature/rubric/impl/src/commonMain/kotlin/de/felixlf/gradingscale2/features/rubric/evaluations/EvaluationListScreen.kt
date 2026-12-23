package de.felixlf.gradingscale2.features.rubric.evaluations

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.dropUnlessResumed
import de.felixlf.gradingscale2.entities.features.rubric.evaluations.EvaluationListCommand
import de.felixlf.gradingscale2.features.rubric.components.currentCriteriaTreeLayout
import de.felixlf.gradingscale2.uicomponents.adaptive.rememberIsResumed
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel

/**
 * Thin stateful route: ViewModel, uiState and the open "New evaluation" window (survives rotation). Taps that navigate
 * are guarded by the resumed state.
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
    val isResumed = rememberIsResumed()
    var overlay by rememberSaveable { mutableStateOf<NewEvaluationOverlay?>(null) }
    LaunchedEffect(rubricId) { viewModel.sendCommand(EvaluationListCommand.Load(rubricId)) }

    EvaluationListContent(
        uiState = uiState,
        layout = layout,
        snackbarHostState = koinInject<SnackbarHostState>(),
        callbacks = EvaluationListCallbacks(
            onBack = dropUnlessResumed(block = onBack),
            // Only from closed: a dismissed New class window may still wait for its running create.
            onNewEvaluation = { if (overlay == null) overlay = NewEvaluationOverlay.Form },
            onChooseFilter = { viewModel.sendCommand(EvaluationListCommand.ChooseFilter(it)) },
            onOpen = { evaluationId -> if (isResumed()) onOpenEvaluation(evaluationId) },
            onStartGrading = { evaluationId, studentId -> if (isResumed()) onStartGrading(evaluationId, studentId) },
        ),
        modifier = modifier,
    )
    NewEvaluationWindows(
        rubricId = rubricId,
        overlay = overlay,
        layout = layout,
        onOverlayChange = { overlay = it },
        onCreated = { classId -> viewModel.sendCommand(EvaluationListCommand.ShowNewEvaluation(classId)) },
        onOpenEvaluation = onOpenEvaluation,
        onStartGrading = onStartGrading,
        newClassWindow = newClassWindow,
    )
}
