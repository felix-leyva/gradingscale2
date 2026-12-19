package de.felixlf.gradingscale2.entities.features.rubric.weights

import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.rubric.WeightMath
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/**
 * Projects internal draft state into immutable [WeightsEditorUIState] snapshots.
 */
internal object WeightsEditorStateProjector {
    fun targetSiblings(draft: WeightsEditorDraftState): PersistentList<Criterion> =
        draft.resolvedParentIndex?.let { parentIndex ->
            draft.sourceCriteria.getOrNull(parentIndex)?.subCriteria ?: persistentListOf()
        } ?: when (draft.scope) {
            WeightEditorScope.MainCriteria -> draft.sourceCriteria
            is WeightEditorScope.SubCriteria -> persistentListOf()
        }

    fun toUIState(draft: WeightsEditorDraftState): WeightsEditorUIState {
        if (!draft.isInitialized) return uninitializedUIState()
        val siblings = targetSiblings(draft)
        if (siblings.isEmpty()) return emptyInitializedUIState(draft)

        val displayPercents = WeightsDonutStateBuilder.computeDisplayPercentages(draft.weights, draft.locks)
        val unlockedCount = draft.locks.count { !it }
        val focusedIndex = draft.focusedIndex.coerceIn(0, siblings.lastIndex)
        val items = buildItems(
            draft = draft,
            siblings = siblings,
            displayPercents = displayPercents,
            unlockedCount = unlockedCount,
            focusedIndex = focusedIndex,
        )
        val geometry = WeightsDonutStateBuilder.buildSlicesAndHandles(
            siblings = siblings,
            weights = draft.weights,
            locks = draft.locks,
            displayPercents = displayPercents,
            focusedIndex = focusedIndex,
        )

        return WeightsEditorUIState(
            isInitialized = true,
            scope = draft.scope,
            items = items,
            focusedIndex = focusedIndex,
            focusedItem = items[focusedIndex],
            slices = geometry.slices,
            handles = geometry.handles,
            isSplitEvenlyEnabled = unlockedCount > 1,
            unlockedCount = unlockedCount,
            inUseWarning = draft.inUseWarning,
        )
    }

    private fun buildItems(
        draft: WeightsEditorDraftState,
        siblings: PersistentList<Criterion>,
        displayPercents: ImmutableList<Int>,
        unlockedCount: Int,
        focusedIndex: Int,
    ): ImmutableList<WeightCriterionItem> = siblings.mapIndexed { index, criterion ->
        val isLocked = draft.locks[index]
        val isSoleUnlocked = !isLocked && unlockedCount == 1
        val lockedOthersPercent = displayPercents.indices
            .filter { otherIndex -> otherIndex != index && draft.locks[otherIndex] }
            .sumOf { otherIndex -> displayPercents[otherIndex] }
        WeightCriterionItem(
            id = criterion.id,
            name = criterion.name,
            weightPercent = displayPercents[index],
            weightFraction = draft.weights[index],
            fieldText = draft.rawFieldTexts[criterion.id] ?: displayPercents[index].toString(),
            isLocked = isLocked,
            canChange = WeightMath.canChange(draft.locks, index),
            isSoleUnlocked = isSoleUnlocked,
            showSoleUnlockedNote = isSoleUnlocked && siblings.size > 1,
            canToggleLock = siblings.size > 1 && !isSoleUnlocked,
            maxAllowedPercent = (100 - lockedOthersPercent).coerceIn(0, 100),
            lockedOthersPercent = lockedOthersPercent,
            isFocused = index == focusedIndex,
            feedback = draft.fieldFeedbacks[criterion.id],
        )
    }.toImmutableList()

    private fun uninitializedUIState(): WeightsEditorUIState = WeightsEditorUIState(
        isInitialized = false,
        scope = WeightEditorScope.MainCriteria,
        items = persistentListOf(),
        focusedIndex = -1,
        focusedItem = null,
        slices = persistentListOf(),
        handles = persistentListOf(),
        isSplitEvenlyEnabled = false,
        unlockedCount = 0,
        inUseWarning = null,
    )

    private fun emptyInitializedUIState(draft: WeightsEditorDraftState): WeightsEditorUIState = WeightsEditorUIState(
        isInitialized = true,
        scope = draft.scope,
        items = persistentListOf(),
        focusedIndex = -1,
        focusedItem = null,
        slices = persistentListOf(),
        handles = persistentListOf(),
        isSplitEvenlyEnabled = false,
        unlockedCount = 0,
        inUseWarning = draft.inUseWarning,
    )
}
