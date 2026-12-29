package de.felixlf.gradingscale2.features.rubric.students

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.dropUnlessResumed
import de.felixlf.gradingscale2.entities.features.rubric.students.EvaluationCommand
import de.felixlf.gradingscale2.features.rubric.components.currentCriteriaTreeLayout
import de.felixlf.gradingscale2.uicomponents.adaptive.rememberIsResumed
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel

/**
 * Thin stateful route: ViewModel, uiState and the view-only overlay (an open form keeps its text on rotation and is
 * closed only when the app was ended), then EvaluationEffects + EvaluationContent + EvaluationOverlays. Navigating taps
 * are guarded by the resumed state.
 */
@Composable
internal fun EvaluationScreen(
    evaluationId: String,
    onBack: () -> Unit,
    onStartGrading: (evaluationId: String, studentId: String) -> Unit,
    editClassWindow: @Composable (classId: String, onDismiss: () -> Unit) -> Unit,
    exportWindow: @Composable (evaluationId: String, onDismiss: () -> Unit) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: EvaluationViewModel = koinViewModel(key = evaluationId),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val layout = currentCriteriaTreeLayout()
    val snackbarHostState = koinInject<SnackbarHostState>()
    val isResumed = rememberIsResumed()
    var overlay by remember { mutableStateOf<EvaluationOverlay?>(null) }
    LaunchedEffect(evaluationId) { viewModel.sendCommand(EvaluationCommand.Load(evaluationId)) }
    val events = remember(viewModel) { viewModel.eventFlow() }
    EvaluationEffects(events = events, onBack = onBack, onOverlayChange = { overlay = it })

    val openGrading: (String) -> Unit = { studentId -> if (isResumed()) onStartGrading(evaluationId, studentId) }
    val callbacks = EvaluationCallbacks(
        onBack = dropUnlessResumed(block = onBack),
        onEditDetails = { overlay = EvaluationOverlay.Details },
        onExport = { overlay = EvaluationOverlay.Export },
        onStartGrading = { uiState.nextStudent?.let { openGrading(it.studentId) } },
        onOpenStudent = openGrading,
        onEditClass = { overlay = EvaluationOverlay.EditClass },
    )

    EvaluationContent(
        uiState = uiState,
        layout = layout,
        callbacks = callbacks,
        snackbarHostState = snackbarHostState,
        showsSnackbars = overlay != EvaluationOverlay.EditClass,
        modifier = modifier,
    )
    EvaluationOverlays(
        overlay = overlay,
        uiState = uiState,
        layout = layout,
        onCommand = viewModel::sendCommand,
        onOverlayChange = { overlay = it },
        editClassWindow = editClassWindow,
        exportWindow = exportWindow,
    )
}
