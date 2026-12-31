package de.felixlf.gradingscale2.features.rubric.editor

import androidx.compose.runtime.Immutable
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditRubricCommand
import de.felixlf.gradingscale2.features.rubric.components.CriteriaTreeCallbacks
import de.felixlf.gradingscale2.features.rubric.components.CriterionDeleteTarget
import de.felixlf.gradingscale2.features.rubric.components.CriterionSplit
import de.felixlf.gradingscale2.features.rubric.components.WeightEditRequest

/** Grouped lambdas of the editor layouts (CriteriaTreeCallbacks precedent) instead of ten parameters. */
@Immutable
internal data class EditRubricCallbacks(
    val onCommand: (EditRubricCommand) -> Unit = {},
    val onBack: () -> Unit = {},
    /** Opens (phone sheet / desktop dropdown) or closes the scale picker. */
    val onScalePickerChange: (open: Boolean) -> Unit = {},
    val onWeightClick: (WeightEditRequest) -> Unit = {},
    val onPieClick: () -> Unit = {},
    val confirmDelete: (target: CriterionDeleteTarget, proceed: () -> Unit) -> Unit = { _, proceed -> proceed() },
    /** Returns whether a question was opened, see [CriteriaTreeCallbacks.confirmSplit]. */
    val confirmSplit: (split: CriterionSplit, proceed: () -> Unit) -> Boolean = { _, _ -> false },
    val onToggleDescriptorMode: () -> Unit = {},
    val onEditingDescriptorsChange: (Boolean) -> Unit = {},
    val onOpenDescriptors: (criterionId: String) -> Unit = {},
    val onDuplicate: () -> Unit = {},
    val onUseForEvaluation: () -> Unit = {},
    /** Null where nothing can be shared: then the editor shows no share button. */
    val onShare: (() -> Unit)? = null,
    val onDeleteRubric: () -> Unit = {},
) {
    /** The tree's callbacks: every change (also its own Undo) becomes UpdateCriteria; deletes and splits ask first. */
    fun toTreeCallbacks(): CriteriaTreeCallbacks = CriteriaTreeCallbacks(
        onCriteriaChange = { onCommand(EditRubricCommand.UpdateCriteria(it)) },
        onWeightClick = onWeightClick,
        onPieClick = onPieClick,
        confirmDelete = confirmDelete,
        confirmSplit = confirmSplit,
    )
}
