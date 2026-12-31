package de.felixlf.gradingscale2.features.rubric.editor

import de.felixlf.gradingscale2.entities.usecases.rubric.CriterionGradeCount
import de.felixlf.gradingscale2.entities.usecases.rubric.RubricUsage
import de.felixlf.gradingscale2.features.rubric.components.CriterionDeleteTarget
import de.felixlf.gradingscale2.features.rubric.components.CriterionSplit
import de.felixlf.gradingscale2.features.rubric.components.WeightEditRequest

/**
 * View-only state of the editor's pickers and modals. Held by the stateful screen, never in UIState (WizardOverlay
 * precedent): it is pure presentation, and the weights modal it opens needs Koin.
 */
internal sealed interface EditorOverlay {
    /** Phone sheet or desktop dropdown of the scale field. */
    data object ScalePicker : EditorOverlay

    data class Weights(val request: WeightEditRequest) : EditorOverlay

    data object SharePie : EditorOverlay

    /** [proceed] is CriteriaTree.confirmDelete's continuation; a lambda is fine because this never enters UIState. */
    data class ConfirmDelete(
        val target: CriterionDeleteTarget,
        val impact: CriterionGradeCount,
        val proceed: () -> Unit,
    ) : EditorOverlay

    /** Like [ConfirmDelete], for CriteriaTree.confirmSplit: the first sub-criterion of a graded criterion. */
    data class ConfirmSplit(
        val split: CriterionSplit,
        val impact: CriterionGradeCount,
        val proceed: () -> Unit,
    ) : EditorOverlay

    /**
     * [refusedBy] is the number of evaluations that a refused deletion counted: the usage on screen can lag behind it, and
     * the question must not come back at once.
     */
    data class DeleteRubric(val refusedBy: Int = 0) : EditorOverlay {
        fun evaluationCount(usage: RubricUsage?): Int = maxOf(usage?.totalEvaluationCount ?: 0, refusedBy)
    }
}
