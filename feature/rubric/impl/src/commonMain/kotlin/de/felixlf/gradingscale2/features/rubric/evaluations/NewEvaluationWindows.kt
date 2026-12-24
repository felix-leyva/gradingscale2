package de.felixlf.gradingscale2.features.rubric.evaluations

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.felixlf.gradingscale2.entities.features.rubric.evaluations.NewEvaluationCommand
import de.felixlf.gradingscale2.entities.features.rubric.evaluations.NewEvaluationUIEvent
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveLayout
import de.felixlf.gradingscale2.utils.ObserveAsEvents
import org.koin.compose.viewmodel.koinViewModel

/**
 * "New evaluation" for any screen that has the button: ViewModel, the Created event and the open window. Composed also
 * while no window is open, so the form opens filled, and an evaluation whose form was closed during the write still opens.
 * Created is an async answer, so it is not guarded by the resumed state.
 *
 * [rubricId] = the form is for this rubric; null = the teacher chooses one. [onCreated] comes before the navigation, so that a list
 * can show the new evaluation when the teacher is back.
 */
@Composable
internal fun NewEvaluationWindows(
    rubricId: String?,
    overlay: NewEvaluationOverlay?,
    layout: AdaptiveLayout,
    onOverlayChange: (NewEvaluationOverlay?) -> Unit,
    onCreated: (classId: String) -> Unit,
    onOpenEvaluation: (evaluationId: String) -> Unit,
    onStartGrading: (evaluationId: String, studentId: String) -> Unit,
    newClassWindow: @Composable (onCreated: (classId: String) -> Unit, onDismiss: () -> Unit) -> Unit,
    viewModel: NewEvaluationViewModel = koinViewModel(key = "new-evaluation-$rubricId"),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val currentOnOverlayChange by rememberUpdatedState(onOverlayChange)
    val currentOnCreated by rememberUpdatedState(onCreated)
    val currentOnOpenEvaluation by rememberUpdatedState(onOpenEvaluation)
    val currentOnStartGrading by rememberUpdatedState(onStartGrading)
    LaunchedEffect(rubricId) { viewModel.sendCommand(NewEvaluationCommand.Load(rubricId)) }
    val events = remember(viewModel) { viewModel.eventFlow() }
    ObserveAsEvents(events) { event ->
        when (event) {
            is NewEvaluationUIEvent.Created -> {
                currentOnOverlayChange(null)
                currentOnCreated(event.classId)
                event.firstStudentId?.let { currentOnStartGrading(event.evaluationId, it) } ?: currentOnOpenEvaluation(event.evaluationId)
            }
        }
    }
    if (overlay != null) {
        NewEvaluationOverlayHost(
            overlay = overlay,
            uiState = uiState,
            layout = layout,
            onOverlayChange = onOverlayChange,
            onCreate = viewModel::sendCommand,
            newClassWindow = newClassWindow,
        )
    }
}
