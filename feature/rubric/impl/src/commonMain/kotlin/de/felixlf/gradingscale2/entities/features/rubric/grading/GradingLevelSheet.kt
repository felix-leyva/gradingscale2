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
    val canApply: Boolean = percentInput is ExactPercentInput.Valid
    val canClear: Boolean = leaf.choice != null
    val isInvalid: Boolean = percentInput is ExactPercentInput.Invalid
    val dashedLevelKey: String? = previewOption?.takeUnless { it.isSelected }?.levelKey
}
