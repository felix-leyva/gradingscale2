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
import de.felixlf.gradingscale2.features.rubric.components.rememberIsResumed
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel

/**
 * Thin stateful route: ViewModel, uiState and the view-only overlay (an open form is lost on rotation, as in the
 * editor), then EvaluationEffects + EvaluationContent + EvaluationOverlays. Navigating taps are guarded by the resumed
 * state. Removal of a row that is not known to be "Not started" asks first (OQ-6); the UIModel may still ask after a
 * fresh read.
 */
@Composable
internal fun EvaluationScreen(
    evaluationId: String,
    onBack: () -> Unit,
    onStartGrading: (evaluationId: String, studentId: String) -> Unit,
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
        onStartGrading = { uiState.firstStudentId?.let(openGrading) },
        onOpenStudent = openGrading,
        onStudentMenuChange = { studentId -> overlay = studentId?.let(EvaluationOverlay::StudentMenu) },
        onRenameStudent = { studentId -> overlay = EvaluationOverlay.RenameStudent(studentId) },
        onRemoveStudent = { studentId ->
            val item = uiState.students.firstOrNull { it.studentId == studentId }
            if (item?.needsRemoveConfirmation == false) {
                overlay = null
                viewModel.sendCommand(EvaluationCommand.RemoveStudent(studentId, confirmed = false))
            } else {
                overlay = EvaluationOverlay.ConfirmRemove(studentId)
            }
        },
        onAddStudents = { text -> viewModel.sendCommand(EvaluationCommand.AddStudents(text)) },
        onPaste = { overlay = EvaluationOverlay.Paste },
    )

    EvaluationContent(
        uiState = uiState,
        layout = layout,
        openMenuStudentId = (overlay as? EvaluationOverlay.StudentMenu)?.studentId,
        callbacks = callbacks,
        snackbarHostState = snackbarHostState,
        modifier = modifier,
    )
    EvaluationOverlays(
        overlay = overlay,
        uiState = uiState,
        layout = layout,
        onCommand = viewModel::sendCommand,
        onOverlayChange = { overlay = it },
    )
}
