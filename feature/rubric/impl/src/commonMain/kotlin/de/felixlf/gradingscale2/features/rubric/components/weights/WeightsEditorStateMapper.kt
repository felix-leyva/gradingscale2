package de.felixlf.gradingscale2.features.rubric.components.weights

import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.rubric.WeightMath
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

/**
 * Pure mapper converting backing [WeightsEditorInputState] into immutable [WeightsEditorUIState]
 * so `WeightsEditorUIModelImpl` stays focused on reactive command and debounce coordination.
 */
internal object WeightsEditorStateMapper {
    fun toUiState(
        scope: WeightsEditorScope,
        siblings: ImmutableList<Criterion>,
        inUseWarning: String?,
        input: WeightsEditorInputState,
    ): WeightsEditorUIState {
        val unlockedCount = input.locks.count { locked -> !locked }
        val isOnlyOneUnlocked = unlockedCount == 1
        val canSplitEvenly = input.weights.size >= 2 && unlockedCount >= 2
        val items = siblings
            .mapIndexed { index, criterion ->
                toItemState(index = index, criterion = criterion, input = input)
            }
            .toImmutableList()
        val handles = WeightsDonutHitTester.unlockedHandles(input.weights, input.locks)
        val canApply = input.weights.isNotEmpty() && WeightMath.sumsToTotal(input.weights)

        return WeightsEditorUIState(
            scope = scope,
            items = items,
            handles = handles,
            focusedIndex = input.focusedIndex,
            inUseWarning = inUseWarning?.takeIf { warning -> warning.isNotBlank() },
            isOnlyOneUnlocked = isOnlyOneUnlocked,
            canSplitEvenly = canSplitEvenly,
            canApply = canApply,
        )
    }

    private fun toItemState(
        index: Int,
        criterion: Criterion,
        input: WeightsEditorInputState,
    ): WeightsEditorItemState {
        val weight = input.weights[index]
        val displayPercent = WeightsEditorPercentMath.fractionToWholePercent(weight)
        val maxPercent = WeightsEditorPercentMath.maxPercentFor(input.weights, input.locks, index)
        val lockedPercent = WeightsEditorPercentMath.lockedPercentFor(maxPercent)
        val isLocked = input.locks[index]
        val canEdit = WeightMath.canChange(input.locks, index)
        val draft = input.drafts[index]

        return WeightsEditorItemState(
            index = index,
            id = criterion.id,
            name = criterion.name,
            weight = weight,
            displayPercent = displayPercent,
            maxPercent = maxPercent,
            lockedPercent = lockedPercent,
            isLocked = isLocked,
            canEdit = canEdit,
            canToggleLock = true,
            isFocused = index == input.focusedIndex,
            fieldText = draft?.text ?: displayPercent.toString(),
            fieldError = draft?.error,
            revertNotice = draft?.revertNotice,
        )
    }
}
