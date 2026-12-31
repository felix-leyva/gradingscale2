package de.felixlf.gradingscale2.features.rubric.editor

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditRubricCommand
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditRubricUIState
import de.felixlf.gradingscale2.features.rubric.components.CriteriaTreeLayout
import de.felixlf.gradingscale2.features.rubric.components.descriptors.DescriptorEditorModelBuilder
import de.felixlf.gradingscale2.features.rubric.components.descriptors.DescriptorSheet
import de.felixlf.gradingscale2.features.rubric.components.share.GradeShareOverlay
import de.felixlf.gradingscale2.features.rubric.weights.WeightsEditorModal
import de.felixlf.gradingscale2.features.rubric.wizard.GradeScaleSheet
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveModal

/**
 * Stateful modal host (the wizard's WizardDialogs + WeightsEditorModal hosting, split out of the screen): the open
 * [EditorOverlay] (weights with the in-use warning, share pie, phone scale sheet, delete and split questions, "Delete rubric") and the
 * phone descriptor sheet for [openCriterionId]. [onCommand] is the screen's wrapper, so weights' UpdateCriteria also
 * clears the scale snackbar.
 */
@Composable
internal fun EditRubricOverlays(
    overlay: EditorOverlay?,
    openCriterionId: String?,
    uiState: EditRubricUIState,
    layout: CriteriaTreeLayout,
    onCommand: (EditRubricCommand) -> Unit,
    onDismissOverlay: () -> Unit,
    onOpenCriterion: (criterionId: String?) -> Unit,
) {
    val isDesktop = layout == CriteriaTreeLayout.Desktop
    when (overlay) {
        is EditorOverlay.Weights -> WeightsEditorModal(
            criteria = uiState.criteria,
            request = overlay.request,
            onApply = { criteria ->
                onCommand(EditRubricCommand.UpdateCriteria(criteria))
                onDismissOverlay()
            },
            onDismiss = onDismissOverlay,
            inUseWarning = weightsInUseWarning(uiState.usage),
        )
        EditorOverlay.SharePie -> GradeShareOverlay(criteria = uiState.criteria, onDismiss = onDismissOverlay, layout = layout)
        EditorOverlay.ScalePicker -> if (!isDesktop) {
            GradeScaleSheet(
                gradeScales = uiState.gradeScales,
                selectedId = uiState.gradeScale?.id,
                subtitle = null,
                onSelect = { onCommand(EditRubricCommand.SelectGradeScale(it)) },
                onDismiss = onDismissOverlay,
            )
        }
        is EditorOverlay.ConfirmDelete -> AdaptiveModal(layout, onDismissOverlay) {
            DeleteCriterionContent(
                title = deleteCriterionTitle(overlay.target),
                body = deleteCriterionBody(overlay.target, overlay.impact),
                layout = layout,
                onCancel = onDismissOverlay,
                onConfirm = {
                    onDismissOverlay()
                    overlay.proceed()
                },
            )
        }
        is EditorOverlay.ConfirmSplit -> AdaptiveModal(layout, onDismissOverlay) {
            SplitCriterionContent(
                split = overlay.split,
                impact = overlay.impact,
                layout = layout,
                onCancel = onDismissOverlay,
                onConfirm = {
                    onDismissOverlay()
                    overlay.proceed()
                },
            )
        }
        is EditorOverlay.DeleteRubric -> AdaptiveModal(layout, onDismissOverlay) {
            DeleteRubricContent(
                rubricName = uiState.name,
                evaluationCount = overlay.evaluationCount(uiState.usage),
                layout = layout,
                isConfirmEnabled = !uiState.isBusy,
                // The window stays until the answer is there: gone, refused or failed.
                onConfirm = { onCommand(EditRubricCommand.DeleteRubric) },
                onDismiss = onDismissOverlay,
            )
        }
        null -> Unit
    }
    if (!isDesktop && openCriterionId != null) {
        val model = remember(uiState.criteria, uiState.levels, uiState.descriptors) {
            DescriptorEditorModelBuilder.build(uiState.criteria, uiState.levels, uiState.descriptors)
        }
        // A criterion deleted or split while its sheet was open closes the sheet, so back is never held by a ghost.
        LaunchedEffect(model, openCriterionId) { if (model.leafById(openCriterionId) == null) onOpenCriterion(null) }
        DescriptorSheet(
            model = model,
            criterionId = openCriterionId,
            onDescriptorChange = { onCommand(EditRubricCommand.EditDescriptor(it)) },
            onNextCriterion = onOpenCriterion,
            onDismiss = { onOpenCriterion(null) },
        )
    }
}
