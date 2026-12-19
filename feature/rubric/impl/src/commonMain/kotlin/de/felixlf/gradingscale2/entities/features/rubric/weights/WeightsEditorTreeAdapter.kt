package de.felixlf.gradingscale2.entities.features.rubric.weights

import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.rubric.WeightMath
import de.felixlf.gradingscale2.features.rubric.components.WeightEditRequest
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.toPersistentList

/**
 * Resolves [WeightEditRequest] targets into isolated [WeightsEditorDraftState] sessions and
 * applies finalized integer percentages back onto the matching level of the caller's tree.
 */
internal object WeightsEditorTreeAdapter {
    fun createInitialDraft(
        criteria: PersistentList<Criterion>,
        request: WeightEditRequest,
        inUseWarning: String?,
    ): WeightsEditorDraftState {
        val resolution = resolveScopeAndSiblings(criteria, request)
        val siblings = resolution.siblings
        val initialWeights = if (siblings.isEmpty()) {
            persistentListOf()
        } else {
            val rawWeights = siblings.map { it.weight }
            if (WeightMath.sumsToTotal(rawWeights)) {
                rawWeights.toPersistentList()
            } else {
                WeightMath.fill(rawWeights).toPersistentList()
            }
        }

        return WeightsEditorDraftState(
            isInitialized = true,
            sourceCriteria = criteria,
            request = request,
            scope = resolution.scope,
            resolvedParentIndex = resolution.parentIndex,
            weights = initialWeights,
            locks = List(siblings.size) { false }.toPersistentList(),
            focusedIndex = resolveInitialFocusedIndex(siblings, request),
            rawFieldTexts = persistentMapOf(),
            fieldFeedbacks = persistentMapOf(),
            inUseWarning = inUseWarning?.takeIf { it.isNotBlank() },
        )
    }

    fun buildUpdatedCriteria(draft: WeightsEditorDraftState): PersistentList<Criterion> {
        val siblings = WeightsEditorStateProjector.targetSiblings(draft)
        if (siblings.isEmpty()) return draft.sourceCriteria

        val finalPercents = WeightsDonutStateBuilder.computeDisplayPercentages(draft.weights, draft.locks)
        val parentIndex = draft.resolvedParentIndex
        return if (parentIndex != null) {
            val parent = draft.sourceCriteria.getOrNull(parentIndex) ?: return draft.sourceCriteria
            val updatedSubs = parent.subCriteria
                .mapIndexed { subIndex, sub -> sub.copy(weight = finalPercents[subIndex] / 100.0) }
                .toPersistentList()
            draft.sourceCriteria.replacingAt(parentIndex, parent.copy(subCriteria = updatedSubs))
        } else if (draft.scope is WeightEditorScope.MainCriteria) {
            draft.sourceCriteria
                .mapIndexed { mainIndex, main -> main.copy(weight = finalPercents[mainIndex] / 100.0) }
                .toPersistentList()
        } else {
            draft.sourceCriteria
        }
    }

    private fun resolveScopeAndSiblings(
        criteria: PersistentList<Criterion>,
        request: WeightEditRequest,
    ): ScopeResolution = when (request) {
        is WeightEditRequest.MainCriteria -> ScopeResolution(
            scope = WeightEditorScope.MainCriteria,
            parentIndex = null,
            siblings = criteria,
        )
        is WeightEditRequest.SubCriteria -> {
            val resolvedIndex = criteria.indexOfFirst { it.id == request.parentCriterionId }
            if (resolvedIndex >= 0) {
                val parent = criteria[resolvedIndex]
                ScopeResolution(
                    scope = WeightEditorScope.SubCriteria(
                        parentName = parent.name,
                        parentIndex = resolvedIndex,
                    ),
                    parentIndex = resolvedIndex,
                    siblings = parent.subCriteria,
                )
            } else {
                ScopeResolution(
                    scope = WeightEditorScope.SubCriteria(
                        parentName = "",
                        parentIndex = request.parentIndex.coerceAtLeast(0),
                    ),
                    parentIndex = null,
                    siblings = persistentListOf(),
                )
            }
        }
    }

    private fun resolveInitialFocusedIndex(
        siblings: PersistentList<Criterion>,
        request: WeightEditRequest,
    ): Int {
        if (siblings.isEmpty()) return -1
        if (request is WeightEditRequest.MainCriteria) {
            val idMatch = siblings.indexOfFirst { it.id == request.criterionId }
            if (idMatch >= 0) return idMatch
        }
        return request.focusedIndex.coerceIn(0, siblings.lastIndex)
    }

    private data class ScopeResolution(
        val scope: WeightEditorScope,
        val parentIndex: Int?,
        val siblings: PersistentList<Criterion>,
    )
}
