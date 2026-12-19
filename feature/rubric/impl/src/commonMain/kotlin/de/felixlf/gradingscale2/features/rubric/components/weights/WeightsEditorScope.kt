package de.felixlf.gradingscale2.features.rubric.components.weights

import androidx.compose.runtime.Immutable

/**
 * Identifies which sibling group is being edited so the header title matches the originating
 * criteria-tree row without coupling the editor to `WeightEditRequest`'s tree ids.
 * Both scopes share the 8-color `RubricColors.criterionColor(index)` palette.
 */
@Immutable
internal sealed interface WeightsEditorScope {
    /** Editing top-level main criteria ("Weights of the main criteria"). */
    data object MainCriteria : WeightsEditorScope

    /**
     * Editing sub-criteria inside a main criterion ("Weights inside %1$s").
     * Blank [parentName] falls back to `Res.string.rubric_criteria_name_missing` in `WeightsEditorTexts`.
     */
    data class SubCriteria(
        val parentName: String,
    ) : WeightsEditorScope
}
