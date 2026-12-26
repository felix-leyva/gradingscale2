package de.felixlf.gradingscale2.entities.features.rubric.grading

import de.felixlf.gradingscale2.entities.rubric.ExactPercentInput

/** The open level sheet with its typed percentage. */
internal data class GradingLevelSheet(
    val leaf: GradingLeafItem,
    val percentText: String,
    val percentInput: ExactPercentInput,
    /** The option the typed value maps to (GradingLevelLookup); drawn dashed unless it is the selected one. */
    val previewOption: GradingLevelOption?,
) {
    /** Valid number AND a level for it; without a level the write would be ignored silently. */
    val canApply: Boolean = percentInput is ExactPercentInput.Valid && previewOption != null
    val canClear: Boolean = leaf.choice != null || leaf.isDamaged
    val isInvalid: Boolean = percentInput is ExactPercentInput.Invalid
    val dashedLevelKey: String? = previewOption?.takeUnless { it.isSelected }?.levelKey
}
