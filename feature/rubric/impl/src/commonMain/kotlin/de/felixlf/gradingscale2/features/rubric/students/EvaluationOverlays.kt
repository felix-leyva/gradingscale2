package de.felixlf.gradingscale2.features.rubric.students

import androidx.compose.runtime.Composable
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_criteria_name_missing
import de.felixlf.gradingscale2.core.ui.resources.rubric_evaluation_delete
import de.felixlf.gradingscale2.core.ui.resources.rubric_evaluation_delete_body
import de.felixlf.gradingscale2.core.ui.resources.rubric_evaluation_delete_title
import de.felixlf.gradingscale2.entities.features.rubric.students.EvaluationCommand
import de.felixlf.gradingscale2.entities.features.rubric.students.EvaluationUIState
import de.felixlf.gradingscale2.features.rubric.components.CriteriaTreeLayout
import de.felixlf.gradingscale2.features.rubric.evaluations.EvaluationDetailsContent
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveModal
import de.felixlf.gradingscale2.uicomponents.adaptive.ConfirmContent
import org.jetbrains.compose.resources.stringResource

/**
 * Stateful modal host (EditRubricOverlays pattern): renders the open [overlay] in an AdaptiveModal and turns each
 * answer into a command.
 */
@Composable
internal fun EvaluationOverlays(
    overlay: EvaluationOverlay?,
    uiState: EvaluationUIState,
    layout: CriteriaTreeLayout,
    onCommand: (EvaluationCommand) -> Unit,
    onOverlayChange: (EvaluationOverlay?) -> Unit,
) {
    val dismiss = { onOverlayChange(null) }
    when (overlay) {
        EvaluationOverlay.Details -> AdaptiveModal(layout, dismiss) {
            EvaluationDetailsContent(
                initialName = uiState.name,
                layout = layout,
                isBusy = uiState.isBusy,
                onSubmit = { name ->
                    onCommand(EvaluationCommand.Rename(name))
                    dismiss()
                },
                onCancel = dismiss,
                onDelete = { onOverlayChange(EvaluationOverlay.ConfirmDelete) },
            )
        }
        EvaluationOverlay.ConfirmDelete -> AdaptiveModal(layout, dismiss) {
            val name = uiState.name.ifBlank { stringResource(Res.string.rubric_criteria_name_missing) }
            ConfirmContent(
                title = stringResource(Res.string.rubric_evaluation_delete_title, name),
                body = stringResource(Res.string.rubric_evaluation_delete_body),
                confirmLabel = stringResource(Res.string.rubric_evaluation_delete),
                layout = layout,
                onConfirm = { onCommand(EvaluationCommand.Delete) },
                onCancel = dismiss,
                isConfirmEnabled = !uiState.isBusy,
            )
        }
        null -> Unit
    }
}
