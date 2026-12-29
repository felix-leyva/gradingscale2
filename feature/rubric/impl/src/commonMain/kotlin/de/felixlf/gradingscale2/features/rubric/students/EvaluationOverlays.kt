package de.felixlf.gradingscale2.features.rubric.students

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_evaluation_delete
import de.felixlf.gradingscale2.core.ui.resources.rubric_evaluation_delete_body
import de.felixlf.gradingscale2.core.ui.resources.rubric_evaluation_delete_title
import de.felixlf.gradingscale2.entities.features.rubric.students.EvaluationCommand
import de.felixlf.gradingscale2.entities.features.rubric.students.EvaluationUIState
import de.felixlf.gradingscale2.features.rubric.components.CriteriaTreeLayout
import de.felixlf.gradingscale2.features.rubric.evaluations.EvaluationDetailsContent
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveModal
import de.felixlf.gradingscale2.uicomponents.adaptive.ConfirmContent
import de.felixlf.gradingscale2.uicomponents.uitext.nameOrMissing
import org.jetbrains.compose.resources.stringResource

/**
 * Stateful modal host (EditRubricOverlays pattern): renders the open [overlay] in an AdaptiveModal and turns each
 * answer into a command; "Edit class" and "Export results" are the windows [editClassWindow] and [exportWindow] bring along. The typed name is kept here, above
 * the AdaptiveModal: its sheet and dialog are two windows, so a state inside them would start again when the layout
 * changes.
 */
@Composable
internal fun EvaluationOverlays(
    overlay: EvaluationOverlay?,
    uiState: EvaluationUIState,
    layout: CriteriaTreeLayout,
    onCommand: (EvaluationCommand) -> Unit,
    onOverlayChange: (EvaluationOverlay?) -> Unit,
    editClassWindow: @Composable (classId: String, onDismiss: () -> Unit) -> Unit,
    exportWindow: @Composable (evaluationId: String, onDismiss: () -> Unit) -> Unit,
) {
    val dismiss = { onOverlayChange(null) }
    when (overlay) {
        EvaluationOverlay.Details -> {
            // Not saveable, like the overlay itself: a restored text would replace the stored name in a later form.
            val nameState = remember { TextFieldState(uiState.name) }
            AdaptiveModal(layout, dismiss) {
                EvaluationDetailsContent(
                    nameState = nameState,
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
        }
        EvaluationOverlay.ConfirmDelete -> AdaptiveModal(layout, dismiss) {
            val name = nameOrMissing(uiState.name)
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
        EvaluationOverlay.EditClass -> editClassWindow(uiState.classId, dismiss)
        EvaluationOverlay.Export -> exportWindow(uiState.evaluationId, dismiss)
        null -> Unit
    }
}
