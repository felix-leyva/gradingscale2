package de.felixlf.gradingscale2.features.rubric.editor

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_criteria_undo
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditRubricCommand
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditRubricUIEvent
import de.felixlf.gradingscale2.features.rubric.components.RouteBackHandler
import de.felixlf.gradingscale2.utils.ObserveAsEvents
import kotlinx.coroutines.flow.Flow
import org.jetbrains.compose.resources.stringResource

/**
 * Route-level effects in one place so the screen stays thin: UIModel events (scale snackbar, navigation through the
 * entry callbacks) and the always-on back handler, routed through EditorBackResolver, so back never pops the editor
 * before its last write is flushed.
 */
@Composable
internal fun EditRubricEffects(
    events: Flow<EditRubricUIEvent>,
    scaleSnackbar: ScaleUndoSnackbar,
    onCommand: (EditRubricCommand) -> Unit,
    onBackAction: (EditorBackAction) -> Unit,
    resolveBack: () -> EditorBackAction,
    onBack: () -> Unit,
    onOpenRubric: (rubricId: String) -> Unit,
    onUseForEvaluation: (rubricId: String) -> Unit,
) {
    val currentOnBack by rememberUpdatedState(onBack)
    val currentOnOpenRubric by rememberUpdatedState(onOpenRubric)
    val currentOnUseForEvaluation by rememberUpdatedState(onUseForEvaluation)
    val currentResolveBack by rememberUpdatedState(resolveBack)
    val currentOnBackAction by rememberUpdatedState(onBackAction)
    val currentOnCommand by rememberUpdatedState(onCommand)
    val undoLabel = stringResource(Res.string.rubric_criteria_undo)

    ObserveAsEvents(events) { event ->
        when (event) {
            is EditRubricUIEvent.ScaleChanged -> scaleSnackbar.show(
                resolveMessage = { scaleChangedMessage(event.gradeScaleName, event.outcome) },
                undoLabel = undoLabel.takeIf { event.previousGradeScaleId != null },
                onUndo = { event.previousGradeScaleId?.let { currentOnCommand(EditRubricCommand.UndoScaleChange(it)) } },
            )
            is EditRubricUIEvent.OpenRubric -> currentOnOpenRubric(event.rubricId)
            is EditRubricUIEvent.OpenEvaluation -> currentOnUseForEvaluation(event.rubricId)
            EditRubricUIEvent.Closed -> currentOnBack()
        }
    }

    RouteBackHandler(onBack = { currentOnBackAction(currentResolveBack()) })
}
