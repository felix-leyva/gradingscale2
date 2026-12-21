package de.felixlf.gradingscale2.features.rubric.weights

import de.felixlf.gradingscale2.entities.features.rubric.weights.WeightCriterionItem
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

/** Same order as the rows (and the board's pieLabel), so what is heard matches what is seen in the list below. */
internal fun weightsDonutSummaryItems(items: ImmutableList<WeightCriterionItem>): ImmutableList<WeightsDonutSummaryItem> =
    items.map { item ->
        WeightsDonutSummaryItem(
            name = item.name,
            isNameMissing = item.name.isBlank(),
            weightPercent = item.weightPercent,
            isLocked = item.isLocked,
        )
    }.toImmutableList()
