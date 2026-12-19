package de.felixlf.gradingscale2.entities.features.rubric.weights

import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.rubric.WeightMath
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.toPersistentList

/**
 * Handles whole-number validation, immediate error marking, 1.5 s / blur / Enter commit or
 * revert, and pre-Apply flushing of pending edits.
 */
internal object WeightsEditorFieldResolver {
    fun evaluateFieldInput(
        draft: WeightsEditorDraftState,
        index: Int,
        rawText: String,
    ): WeightsEditorDraftState {
        val siblings = WeightsEditorStateProjector.targetSiblings(draft)
        if (index !in siblings.indices || !WeightMath.canChange(draft.locks, index)) return draft

        val criterionId = siblings[index].id
        val displayPercents = WeightsDonutStateBuilder.computeDisplayPercentages(draft.weights, draft.locks)
        val validation = WeightsEditorFieldValidator.validate(
            rawText = rawText,
            index = index,
            locks = draft.locks,
            displayPercents = displayPercents,
        )
        val updatedTexts = draft.rawFieldTexts.putting(criterionId, rawText)
        val updatedFeedbacks = when (validation) {
            is WeightsEditorFieldValidator.Result.Valid -> draft.fieldFeedbacks.removing(criterionId)
            is WeightsEditorFieldValidator.Result.Invalid -> draft.fieldFeedbacks.putting(
                criterionId,
                WeightFieldFeedback.ImmediateError(validation.reason),
            )
        }
        return draft.copy(
            focusedIndex = index,
            rawFieldTexts = updatedTexts,
            fieldFeedbacks = updatedFeedbacks,
        )
    }

    fun resolveFieldCommitById(
        draft: WeightsEditorDraftState,
        criterionId: String,
    ): WeightsEditorDraftState {
        val siblings = WeightsEditorStateProjector.targetSiblings(draft)
        val index = siblings.indexOfFirst { it.id == criterionId }
        if (index < 0) return draft

        val rawText = draft.rawFieldTexts[criterionId] ?: return draft
        if (!WeightMath.canChange(draft.locks, index)) {
            return draft.copy(
                rawFieldTexts = draft.rawFieldTexts.removing(criterionId),
                fieldFeedbacks = draft.fieldFeedbacks.removing(criterionId),
            )
        }

        val displayPercents = WeightsDonutStateBuilder.computeDisplayPercentages(draft.weights, draft.locks)
        return when (val validation = WeightsEditorFieldValidator.validate(rawText, index, draft.locks, displayPercents)) {
            is WeightsEditorFieldValidator.Result.Valid -> {
                val rebalanced = WeightMath.rebalance(
                    weights = draft.weights,
                    locks = draft.locks,
                    index = index,
                    value = validation.percent / 100.0,
                ).toPersistentList()
                draft.copy(
                    weights = rebalanced,
                    focusedIndex = index,
                    rawFieldTexts = draft.rawFieldTexts.removing(criterionId),
                    fieldFeedbacks = draft.fieldFeedbacks.removing(criterionId),
                )
            }
            is WeightsEditorFieldValidator.Result.Invalid -> draft.copy(
                focusedIndex = index,
                rawFieldTexts = draft.rawFieldTexts.removing(criterionId),
                fieldFeedbacks = draft.fieldFeedbacks.putting(
                    criterionId,
                    WeightFieldFeedback.Reverted(
                        previousPercent = displayPercents[index],
                        reason = validation.reason,
                    ),
                ),
            )
        }
    }

    fun resolveForApply(
        draft: WeightsEditorDraftState,
        buildUpdatedCriteria: (WeightsEditorDraftState) -> PersistentList<Criterion>,
    ): WeightsEditorApplyResult {
        val siblings = WeightsEditorStateProjector.targetSiblings(draft)
        if (siblings.isEmpty()) {
            return WeightsEditorApplyResult.Applied(
                updatedDraft = draft.copy(rawFieldTexts = persistentMapOf(), fieldFeedbacks = persistentMapOf()),
                updatedCriteria = buildUpdatedCriteria(draft),
            )
        }

        val displayPercents = WeightsDonutStateBuilder.computeDisplayPercentages(draft.weights, draft.locks)
        val invalidPending = collectInvalidPendingEntries(draft, siblings, displayPercents)
        if (invalidPending.isNotEmpty()) {
            val clearedTexts = invalidPending.fold(draft.rawFieldTexts) { acc, entry -> acc.removing(entry.criterionId) }
            val revertedFeedbacks = invalidPending.fold(draft.fieldFeedbacks) { acc, entry ->
                acc.putting(entry.criterionId, WeightFieldFeedback.Reverted(entry.previousPercent, entry.reason))
            }
            return WeightsEditorApplyResult.RevertedInvalid(
                updatedDraft = draft.copy(rawFieldTexts = clearedTexts, fieldFeedbacks = revertedFeedbacks),
            )
        }

        val flushedDraft = siblings
            .fold(draft) { current, criterion ->
                if (criterion.id in current.rawFieldTexts) {
                    resolveFieldCommitById(current, criterion.id)
                } else {
                    current
                }
            }
            .copy(rawFieldTexts = persistentMapOf(), fieldFeedbacks = persistentMapOf())
        return WeightsEditorApplyResult.Applied(
            updatedDraft = flushedDraft,
            updatedCriteria = buildUpdatedCriteria(flushedDraft),
        )
    }

    private fun collectInvalidPendingEntries(
        draft: WeightsEditorDraftState,
        siblings: PersistentList<Criterion>,
        displayPercents: ImmutableList<Int>,
    ): List<InvalidPendingEntry> = siblings.mapIndexedNotNull { index, criterion ->
        val raw = draft.rawFieldTexts[criterion.id] ?: return@mapIndexedNotNull null
        when (val validation = WeightsEditorFieldValidator.validate(raw, index, draft.locks, displayPercents)) {
            is WeightsEditorFieldValidator.Result.Valid -> null
            is WeightsEditorFieldValidator.Result.Invalid -> InvalidPendingEntry(
                criterionId = criterion.id,
                previousPercent = displayPercents[index],
                reason = validation.reason,
            )
        }
    }

    private data class InvalidPendingEntry(
        val criterionId: String,
        val previousPercent: Int,
        val reason: WeightFieldFeedback.InvalidReason,
    )
}
