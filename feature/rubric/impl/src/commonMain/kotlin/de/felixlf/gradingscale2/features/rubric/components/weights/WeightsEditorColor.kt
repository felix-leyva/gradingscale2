package de.felixlf.gradingscale2.features.rubric.components.weights

import androidx.compose.ui.graphics.Color
import de.felixlf.gradingscale2.theme.RubricColors

/**
 * Both main criteria and sub-criteria use the categorical 8-hue `criterionColor(index)` palette
 * (never `subCriterionColor` tints) inside the weights editor so adjacent slices stay maximally distinct.
 */
internal fun RubricColors.weightsEditorColor(
    scope: WeightsEditorScope,
    index: Int,
): Color = when (scope) {
    WeightsEditorScope.MainCriteria,
    is WeightsEditorScope.SubCriteria,
    -> criterionColor(index)
}
