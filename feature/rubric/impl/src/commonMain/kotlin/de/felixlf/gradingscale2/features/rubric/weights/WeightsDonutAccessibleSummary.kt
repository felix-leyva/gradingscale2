package de.felixlf.gradingscale2.features.rubric.weights

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_criteria_name_missing
import de.felixlf.gradingscale2.core.ui.resources.rubric_weights_donut_a11y_item
import de.felixlf.gradingscale2.core.ui.resources.rubric_weights_donut_a11y_item_locked
import de.felixlf.gradingscale2.core.ui.resources.rubric_weights_donut_a11y_summary
import de.felixlf.gradingscale2.entities.features.rubric.weights.WeightCriterionItem
import kotlinx.collections.immutable.ImmutableList
import org.jetbrains.compose.resources.stringResource

private const val ITEM_SEPARATOR = "; "

/**
 * One sentence for the donut Canvas, which has no child semantics, listing every share like the board's label:
 * "Criteria weights: Vocabulary 30%; Grammar 40%, locked; Execution 30%". Composable only because the strings are
 * resources.
 */
@Composable
internal fun weightsDonutAccessibleSummary(items: ImmutableList<WeightCriterionItem>): String {
    val summaryItems = remember(items) { weightsDonutSummaryItems(items) }
    val itemTexts = summaryItems.map { item -> summaryItemText(item) }
    return stringResource(Res.string.rubric_weights_donut_a11y_summary, itemTexts.joinToString(separator = ITEM_SEPARATOR))
}

@Composable
private fun summaryItemText(item: WeightsDonutSummaryItem): String = stringResource(
    if (item.isLocked) Res.string.rubric_weights_donut_a11y_item_locked else Res.string.rubric_weights_donut_a11y_item,
    if (item.isNameMissing) stringResource(Res.string.rubric_criteria_name_missing) else item.name,
    item.weightPercent,
)
