package de.felixlf.gradingscale2.features.rubric.editor

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_criteria_undo
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditRubricCommand
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditRubricUIEvent
import de.felixlf.gradingscale2.entities.rubric.RubricPart
import de.felixlf.gradingscale2.features.rubric.components.PendingUndos
import de.felixlf.gradingscale2.features.rubric.components.RouteBackHandler
import de.felixlf.gradingscale2.utils.ObserveAsEvents
import kotlinx.coroutines.flow.Flow
import org.jetbrains.compose.resources.stringResource

/**
 * Route-level effects in one place so the screen stays thin: UIModel events (scale snackbar, the note about another device,
 * the "New evaluation" form, the "Delete rubric" window, navigation through the entry callbacks) and the always-on back
 * handler, routed through EditorBackResolver, so back never pops the editor before its last write is flushed.
 */
@Composable
internal fun EditRubricEffects(
    events: Flow<EditRubricUIEvent>,
    scaleSnackbar: ScaleUndoSnackbar,
    noteSnackbar: OtherDeviceNoteSnackbar,
    pendingUndos: PendingUndos,
    canUndoScaleChange: Boolean,
    onCommand: (EditRubricCommand) -> Unit,
    onBackAction: (EditorBackAction) -> Unit,
    resolveBack: () -> EditorBackAction,
    onBack: () -> Unit,
    onOpenRubric: (rubricId: String) -> Unit,
    onOpenNewEvaluation: () -> Unit,
    onOpenShare: () -> Unit,
    onDeletionWindowChange: (EditorOverlay.DeleteRubric?) -> Unit,
) {
    val currentOnBack by rememberUpdatedState(onBack)
    val currentOnOpenRubric by rememberUpdatedState(onOpenRubric)
    val currentOnOpenNewEvaluation by rememberUpdatedState(onOpenNewEvaluation)
    val currentOnOpenShare by rememberUpdatedState(onOpenShare)
    val currentOnDeletionWindowChange by rememberUpdatedState(onDeletionWindowChange)
    val currentResolveBack by rememberUpdatedState(resolveBack)
    val currentOnBackAction by rememberUpdatedState(onBackAction)
    val currentOnCommand by rememberUpdatedState(onCommand)
    val undoLabel = stringResource(Res.string.rubric_criteria_undo)

    val showScaleChange: (EditRubricUIEvent.ScaleChanged, Boolean) -> Unit = { event, isOfferedAgain ->
        scaleSnackbar.show(
            isOfferedAgain = isOfferedAgain,
            resolveMessage = { scaleChangedMessage(event.gradeScaleName, event.outcome) },
            undoLabel = undoLabel.takeIf { event.previousGradeScaleId != null },
            onUndo = { event.previousGradeScaleId?.let { currentOnCommand(EditRubricCommand.UndoScaleChange(it)) } },
        )
        pendingUndos.gradeScale = event.takeIf { it.previousGradeScaleId != null }
        // Undo of a deletion would bring its grades back on levels of the old scale.
        pendingUndos.criteria = null
    }
    // While the screen was hidden, the previous scale can have been deleted, or the scale locked by a first grade.
    LaunchedEffect(canUndoScaleChange) { if (!canUndoScaleChange && pendingUndos.gradeScale != null) scaleSnackbar.clear() }
    LaunchedEffect(pendingUndos) { pendingUndos.gradeScale?.let { showScaleChange(it, true) } }
    LaunchedEffect(noteSnackbar) { noteSnackbar.offer() }

    ObserveAsEvents(events) { event ->
        when (event) {
            is EditRubricUIEvent.ScaleChanged -> showScaleChange(event, false)
            is EditRubricUIEvent.OtherDeviceChanged -> {
                // Undo would put a scale back that the other device has replaced.
                if (RubricPart.Levels in event.note.parts) scaleSnackbar.clear()
                noteSnackbar.add(event.note)
            }
            is EditRubricUIEvent.OpenRubric -> currentOnOpenRubric(event.rubricId)
            EditRubricUIEvent.OpenNewEvaluation -> currentOnOpenNewEvaluation()
            EditRubricUIEvent.OpenShare -> currentOnOpenShare()
            is EditRubricUIEvent.RubricDeletionRefused -> currentOnDeletionWindowChange(EditorOverlay.DeleteRubric(event.evaluationCount))
            // Its message would lie under the window.
            EditRubricUIEvent.RubricDeletionFailed -> currentOnDeletionWindowChange(null)
            EditRubricUIEvent.Closed -> {
                currentOnDeletionWindowChange(null)
                currentOnBack()
            }
        }
    }

    RouteBackHandler(onBack = { currentOnBackAction(currentResolveBack()) })
}
