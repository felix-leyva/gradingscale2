package de.felixlf.gradingscale2.features.rubric.students

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_criteria_name_missing
import de.felixlf.gradingscale2.core.ui.resources.rubric_evaluation_delete
import de.felixlf.gradingscale2.core.ui.resources.rubric_evaluation_delete_body
import de.felixlf.gradingscale2.core.ui.resources.rubric_evaluation_delete_title
import de.felixlf.gradingscale2.core.ui.resources.rubric_students_remove
import de.felixlf.gradingscale2.core.ui.resources.rubric_students_remove_body
import de.felixlf.gradingscale2.core.ui.resources.rubric_students_remove_title
import de.felixlf.gradingscale2.entities.features.rubric.students.EvaluationCommand
import de.felixlf.gradingscale2.entities.features.rubric.students.EvaluationUIState
import de.felixlf.gradingscale2.entities.features.rubric.students.StudentStatusItem
import de.felixlf.gradingscale2.features.rubric.components.AdaptiveModal
import de.felixlf.gradingscale2.features.rubric.components.ConfirmContent
import de.felixlf.gradingscale2.features.rubric.components.CriteriaTreeLayout
import de.felixlf.gradingscale2.features.rubric.evaluations.EvaluationDetailsContent
import de.felixlf.gradingscale2.features.rubric.evaluations.EvaluationDetailsMode
import org.jetbrains.compose.resources.stringResource

/**
 * Stateful modal host (EditRubricOverlays pattern): renders the open [overlay] in an AdaptiveModal and turns each
 * answer into a command. An overlay for a student that is gone meanwhile closes itself, so back is never held by a
 * form for nothing.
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
                mode = EvaluationDetailsMode.Edit,
                initialName = uiState.name,
                initialGroupName = uiState.groupName,
                layout = layout,
                isBusy = uiState.isBusy,
                onSubmit = { name, groupName ->
                    onCommand(EvaluationCommand.UpdateDetails(name, groupName))
                    dismiss()
                },
                onCancel = dismiss,
                onDelete = { onOverlayChange(EvaluationOverlay.ConfirmDelete) },
            )
        }
        is EvaluationOverlay.RenameStudent -> StudentOverlay(uiState, overlay.studentId, dismiss) { student ->
            AdaptiveModal(layout, dismiss) {
                StudentNameContent(
                    initialName = student.name,
                    layout = layout,
                    onSave = { name ->
                        onCommand(EvaluationCommand.RenameStudent(student.studentId, name))
                        dismiss()
                    },
                    onCancel = dismiss,
                )
            }
        }
        is EvaluationOverlay.ConfirmRemove -> StudentOverlay(uiState, overlay.studentId, dismiss) { student ->
            val name = student.name.ifBlank { stringResource(Res.string.rubric_criteria_name_missing) }
            AdaptiveModal(layout, dismiss) {
                ConfirmContent(
                    title = stringResource(Res.string.rubric_students_remove_title, name),
                    body = stringResource(Res.string.rubric_students_remove_body),
                    confirmLabel = stringResource(Res.string.rubric_students_remove),
                    layout = layout,
                    onConfirm = {
                        onCommand(EvaluationCommand.RemoveStudent(student.studentId, confirmed = true))
                        dismiss()
                    },
                    onCancel = dismiss,
                )
            }
        }
        EvaluationOverlay.Paste -> AdaptiveModal(layout, dismiss) {
            PasteStudentsContent(
                layout = layout,
                onAdd = { text ->
                    onCommand(EvaluationCommand.AddStudents(text))
                    dismiss()
                },
                onCancel = dismiss,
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
        is EvaluationOverlay.StudentMenu, null -> Unit
    }
}

/** Renders [content] for the student, or closes the overlay when the student is no longer in the list. */
@Composable
private fun StudentOverlay(
    uiState: EvaluationUIState,
    studentId: String,
    onGone: () -> Unit,
    content: @Composable (StudentStatusItem) -> Unit,
) {
    val student = uiState.students.firstOrNull { it.studentId == studentId }
    if (student == null) LaunchedEffect(studentId) { onGone() } else content(student)
}
