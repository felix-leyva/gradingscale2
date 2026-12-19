package de.felixlf.gradingscale2.features.rubric.components.weights

import de.felixlf.gradingscale2.entities.rubric.WeightMath
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toPersistentMap

/**
 * Pure draft-resolution logic shared by debounce expiry, blur/Enter commit, and Apply flush so
 * `WeightsEditorUIModelImpl` stays focused on command routing and coroutine timer lifecycles.
 */
internal object WeightsEditorDraftResolver {
    fun buildDraft(
        input: WeightsEditorInputState,
        index: Int,
        text: String,
    ): WeightsEditorFieldDraft {
        val maxPercent = WeightsEditorPercentMath.maxPercentFor(input.weights, input.locks, index)
        val lockedPercent = WeightsEditorPercentMath.lockedPercentFor(maxPercent)
        val validation = WeightsEditorPercentMath.validateWholePercentInput(text, maxPercent, lockedPercent)
        val error = (validation as? WeightsEditorFieldValidation.Invalid)?.error
        return WeightsEditorFieldDraft(text = text, error = error, revertNotice = null)
    }

    fun commitDraft(
        input: WeightsEditorInputState,
        index: Int,
    ): WeightsEditorInputState {
        val draft = input.drafts[index] ?: return input
        if (draft.revertNotice != null) return input
        if (index !in input.weights.indices || !WeightMath.canChange(input.locks, index)) {
            return input.copy(drafts = input.drafts.toPersistentMap().removing(index))
        }
        val maxPercent = WeightsEditorPercentMath.maxPercentFor(input.weights, input.locks, index)
        val lockedPercent = WeightsEditorPercentMath.lockedPercentFor(maxPercent)
        return when (val result = WeightsEditorPercentMath.validateWholePercentInput(draft.text, maxPercent, lockedPercent)) {
            is WeightsEditorFieldValidation.Valid -> {
                val fraction = WeightsEditorPercentMath.wholePercentToFraction(result.percent)
                val updatedWeights = WeightMath.rebalance(input.weights, input.locks, index, fraction).toImmutableList()
                input.copy(weights = updatedWeights, drafts = input.drafts.toPersistentMap().removing(index))
            }
            is WeightsEditorFieldValidation.Invalid -> {
                val previousPercent = WeightsEditorPercentMath.fractionToWholePercent(input.weights[index])
                val reverted = WeightsEditorFieldDraft(
                    text = previousPercent.toString(),
                    error = null,
                    revertNotice = WeightsEditorRevertNotice(previousPercent = previousPercent, reason = result.error),
                )
                input.copy(drafts = input.drafts.toPersistentMap().putting(index, reverted))
            }
        }
    }

    fun flushValidDrafts(input: WeightsEditorInputState): ImmutableList<Double> =
        input.drafts.entries
            .sortedBy { entry -> entry.key }
            .fold(input.weights) { weights, (index, draft) ->
                if (draft.revertNotice != null || index !in weights.indices || !WeightMath.canChange(input.locks, index)) {
                    weights
                } else {
                    val maxPercent = WeightsEditorPercentMath.maxPercentFor(weights, input.locks, index)
                    val lockedPercent = WeightsEditorPercentMath.lockedPercentFor(maxPercent)
                    val result = WeightsEditorPercentMath.validateWholePercentInput(draft.text, maxPercent, lockedPercent)
                    if (result is WeightsEditorFieldValidation.Valid) {
                        val fraction = WeightsEditorPercentMath.wholePercentToFraction(result.percent)
                        WeightMath.rebalance(weights, input.locks, index, fraction).toImmutableList()
                    } else {
                        weights
                    }
                }
            }
}
