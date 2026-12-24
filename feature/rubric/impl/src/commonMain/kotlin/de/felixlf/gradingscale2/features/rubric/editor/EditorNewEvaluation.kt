package de.felixlf.gradingscale2.features.rubric.editor

import androidx.compose.runtime.Composable
import de.felixlf.gradingscale2.features.rubric.components.CriteriaTreeLayout
import de.felixlf.gradingscale2.features.rubric.evaluations.NewEvaluationOverlay
import de.felixlf.gradingscale2.features.rubric.evaluations.NewEvaluationViewModel
import de.felixlf.gradingscale2.features.rubric.evaluations.NewEvaluationWindows

/**
 * "New evaluation" over the editor, for the rubric that is being edited. A class without students has nobody to grade:
 * then [onStartGrading] gets no student. Stateful, so the editor's previews never contain it.
 */
@Composable
internal fun EditorNewEvaluation(
    rubricId: String,
    overlay: NewEvaluationOverlay?,
    layout: CriteriaTreeLayout,
    onOverlayChange: (NewEvaluationOverlay?) -> Unit,
    onStartGrading: (evaluationId: String, studentId: String?) -> Unit,
    newClassWindow: @Composable (onCreated: (classId: String) -> Unit, onDismiss: () -> Unit) -> Unit,
    viewModel: NewEvaluationViewModel,
) = NewEvaluationWindows(
    rubricId = rubricId,
    overlay = overlay,
    layout = layout,
    onOverlayChange = onOverlayChange,
    onOpenEvaluation = { evaluationId -> onStartGrading(evaluationId, null) },
    onStartGrading = onStartGrading,
    newClassWindow = newClassWindow,
    viewModel = viewModel,
)
