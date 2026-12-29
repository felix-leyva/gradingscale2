package de.felixlf.gradingscale2.entities.features.rubric.weights

import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.rubric.WeightMath
import de.felixlf.gradingscale2.features.rubric.components.WeightEditRequest
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.toPersistentList

/**
 * Pure state-transition functions delegating scaling, locking, and bounds checks to [WeightMath]
 * and whole-percent quantization to [WeightsDonutStateBuilder] so every state sums to 100 %.
 */
internal object WeightsEditorReducer {

    /** Builds the initial isolated draft for main or sub-criteria from [request], resolving parent index safely. */
    fun createInitialDraft(
        criteria: PersistentList<Criterion>,
        request: WeightEditRequest,
        inUseWarning: String?,
    ): WeightsEditorDraftState = WeightsEditorTreeAdapter.createInitialDraft(criteria, request, inUseWarning)

    /**
     * The draft for a tree or warning that changed under the open editor (another device). On the same tree only the warning
     * changes. On another one the weights that the teacher has set here stay if they still fit, that is if the criteria are the
     * same ones. Null: start again from [criteria].
     */
    fun moveTo(
        draft: WeightsEditorDraftState,
        criteria: PersistentList<Criterion>,
        request: WeightEditRequest,
        inUseWarning: String?,
    ): WeightsEditorDraftState? {
        if (!draft.isInitialized || draft.request != request) return null
        val moved = createInitialDraft(criteria, request, inUseWarning)
        if (draft.sourceCriteria == criteria) return draft.copy(inUseWarning = moved.inUseWarning).takeIf { it != draft }
        val opened = createInitialDraft(draft.sourceCriteria, request, draft.inUseWarning)
        val isUntouched = draft.copy(focusedIndex = opened.focusedIndex) == opened
        if (isUntouched || siblingIds(moved) != siblingIds(draft)) return null
        return moved.copy(
            weights = draft.weights,
            locks = draft.locks,
            focusedIndex = draft.focusedIndex,
            rawFieldTexts = draft.rawFieldTexts,
            fieldFeedbacks = draft.fieldFeedbacks,
        )
    }

    /** Updates the focused donut slice index if valid. */
    fun focusCriterion(
        draft: WeightsEditorDraftState,
        index: Int,
    ): WeightsEditorDraftState {
        if (!draft.isInitialized || index !in draft.weights.indices) return draft
        return draft.copy(focusedIndex = index)
    }

    /** Transfers weight between unlocked adjacent siblings [leftIndex] and `leftIndex + 1`. */
    fun applyBoundaryDrag(
        draft: WeightsEditorDraftState,
        leftIndex: Int,
        newLeftFraction: Double,
    ): WeightsEditorDraftState {
        if (leftIndex < 0 || leftIndex + 1 >= draft.weights.size) return draft
        if (draft.locks[leftIndex] || draft.locks[leftIndex + 1]) return draft
        if (!newLeftFraction.isFinite()) return draft

        val othersSum = draft.weights.indices
            .filter { it != leftIndex && it != leftIndex + 1 }
            .sumOf { draft.weights[it] }
        val pairTotal = (WeightMath.TOTAL - othersSum).coerceAtLeast(0.0)
        val clampedLeft = normalizeZero(newLeftFraction.coerceIn(0.0, pairTotal))
        val newRight = normalizeZero((pairTotal - clampedLeft).coerceAtLeast(0.0))

        return draft.copy(
            weights = draft.weights
                .replacingAt(leftIndex, clampedLeft)
                .replacingAt(leftIndex + 1, newRight),
            rawFieldTexts = persistentMapOf(),
            fieldFeedbacks = persistentMapOf(),
        )
    }

    /** Rebalances an unlocked criterion from an integer percentage slider or committed field value. */
    fun applyWeightPercent(
        draft: WeightsEditorDraftState,
        index: Int,
        percent: Int,
    ): WeightsEditorDraftState {
        if (index !in draft.weights.indices || !WeightMath.canChange(draft.locks, index)) return draft
        val displayPercents = computeDisplayPercentages(draft.weights, draft.locks)
        val maxAllowed = WeightsDonutStateBuilder.maxAllowedPercent(index, displayPercents, draft.locks)
        val clampedPercent = percent.coerceIn(0, maxAllowed)

        val rebalanced = WeightMath.rebalance(
            weights = draft.weights,
            locks = draft.locks,
            index = index,
            value = clampedPercent / 100.0,
        ).toPersistentList()

        return draft.copy(
            weights = rebalanced,
            focusedIndex = index,
            rawFieldTexts = persistentMapOf(),
            fieldFeedbacks = persistentMapOf(),
        )
    }

    /**
     * Toggles lock status. When locking (`false -> true`), snaps [index] to its displayed integer
     * (`percent / 100.0`) and rescales unlocked siblings to `1.0 - sum(locked)` via
     * [WeightMath.rebalance] so locked integer percentages never drift by ±1 % on later edits.
     *
     * The last unlocked weight cannot be locked, although #15 OQ-2 allowed it (#55): the locked weights already fix its
     * value, so a lock would change nothing.
     */
    fun toggleLock(
        draft: WeightsEditorDraftState,
        index: Int,
    ): WeightsEditorDraftState {
        if (index !in draft.weights.indices) return draft
        val wasLocked = draft.locks[index]
        val unlockedCount = draft.locks.count { !it }
        if (!wasLocked && unlockedCount <= 1) return draft

        val updatedWeights = if (!wasLocked) {
            val displayPercents = computeDisplayPercentages(draft.weights, draft.locks)
            WeightMath.rebalance(
                weights = draft.weights,
                locks = draft.locks,
                index = index,
                value = displayPercents[index] / 100.0,
            ).toPersistentList()
        } else {
            draft.weights
        }

        return draft.copy(
            weights = updatedWeights,
            locks = draft.locks.replacingAt(index, !wasLocked),
            rawFieldTexts = persistentMapOf(),
            fieldFeedbacks = persistentMapOf(),
        )
    }

    /** Evenly splits `100 % - sum(locked)` across unlocked siblings via [WeightMath.splitEvenly]. */
    fun splitEvenly(draft: WeightsEditorDraftState): WeightsEditorDraftState {
        if (draft.weights.isEmpty() || draft.locks.count { !it } <= 1) return draft
        val split = WeightMath.splitEvenly(draft.weights, draft.locks).toPersistentList()
        return draft.copy(
            weights = split,
            rawFieldTexts = persistentMapOf(),
            fieldFeedbacks = persistentMapOf(),
        )
    }

    /** Validates raw keystrokes immediately without blocking typing ("mark, don't block"). */
    fun evaluateFieldInput(
        draft: WeightsEditorDraftState,
        index: Int,
        rawText: String,
    ): WeightsEditorDraftState = WeightsEditorFieldResolver.evaluateFieldInput(draft, index, rawText)

    /** Resolves a pending field edit after the 1.5 s debounce timer, blur, or keyboard Enter. */
    fun resolveFieldCommitById(
        draft: WeightsEditorDraftState,
        criterionId: String,
    ): WeightsEditorDraftState = WeightsEditorFieldResolver.resolveFieldCommitById(draft, criterionId)

    fun resolveForApply(draft: WeightsEditorDraftState): WeightsEditorApplyResult =
        WeightsEditorFieldResolver.resolveForApply(draft, ::buildUpdatedCriteria)

    fun criterionIdAt(
        draft: WeightsEditorDraftState,
        index: Int,
    ): String? = WeightsEditorStateProjector.targetSiblings(draft).getOrNull(index)?.id

    fun canEditAt(
        draft: WeightsEditorDraftState,
        index: Int,
    ): Boolean = index in draft.locks.indices && WeightMath.canChange(draft.locks, index)

    /** Projects internal draft weights, locks, and feedbacks into [WeightsEditorUIState]. */
    fun toUIState(draft: WeightsEditorDraftState): WeightsEditorUIState =
        WeightsEditorStateProjector.toUIState(draft)

    /** Applies the shown integer percentages onto the matching level of the caller's tree; unchanged ones keep it as it is. */
    fun buildUpdatedCriteria(draft: WeightsEditorDraftState): PersistentList<Criterion> =
        WeightsEditorTreeAdapter.buildUpdatedCriteria(draft)

    /**
     * Quantizes [weights] to integers summing to 100 while preserving locked criteria's exact
     * integers.
     */
    fun computeDisplayPercentages(
        weights: ImmutableList<Double>,
        locks: ImmutableList<Boolean>,
    ): ImmutableList<Int> = WeightsDonutStateBuilder.computeDisplayPercentages(weights, locks)

    private fun siblingIds(draft: WeightsEditorDraftState): List<String> =
        WeightsEditorStateProjector.targetSiblings(draft).map { it.id }

    private fun normalizeZero(value: Double): Double = if (value == 0.0) 0.0 else value
}
