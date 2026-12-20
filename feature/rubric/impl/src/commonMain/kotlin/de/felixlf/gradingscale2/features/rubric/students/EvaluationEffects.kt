package de.felixlf.gradingscale2.features.rubric.students

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import de.felixlf.gradingscale2.entities.features.rubric.students.EvaluationUIEvent
import de.felixlf.gradingscale2.utils.ObserveAsEvents
import kotlinx.coroutines.flow.Flow

/**
 * Route-level UIModel events in one place so the screen stays thin: Deleted pops the entry (async answer, no resumed
 * guard), DeleteFailed closes the confirmation so its snackbar shows, ConfirmRemoval opens the same confirmation a
 * graded row opens directly.
 */
@Composable
internal fun EvaluationEffects(
    events: Flow<EvaluationUIEvent>,
    onBack: () -> Unit,
    onOverlayChange: (EvaluationOverlay?) -> Unit,
) {
    val currentOnBack by rememberUpdatedState(onBack)
    val currentOnOverlayChange by rememberUpdatedState(onOverlayChange)
    ObserveAsEvents(events) { event ->
        when (event) {
            EvaluationUIEvent.Deleted -> {
                currentOnOverlayChange(null)
                currentOnBack()
            }
            EvaluationUIEvent.DeleteFailed -> currentOnOverlayChange(null)
            is EvaluationUIEvent.ConfirmRemoval -> currentOnOverlayChange(EvaluationOverlay.ConfirmRemove(event.studentId))
        }
    }
}
