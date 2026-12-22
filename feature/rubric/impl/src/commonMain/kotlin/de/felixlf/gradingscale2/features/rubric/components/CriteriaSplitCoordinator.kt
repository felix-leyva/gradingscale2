package de.felixlf.gradingscale2.features.rubric.components

import androidx.compose.runtime.Stable
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.PersistentSet

private typealias CriteriaEdit = (criteria: PersistentList<Criterion>, collapsedIds: PersistentSet<String>) -> CriteriaEditResult?

/**
 * The only path for the two edits that can put a sub-criterion under a directly graded criterion: add and drop. The
 * next save deletes the grades of such a criterion, so the teacher is asked before anything changes.
 */
@Stable
internal class CriteriaSplitCoordinator(
    private val state: CriteriaTreeState,
    private val getLatestCriteria: () -> PersistentList<Criterion>,
    private val getLatestCallbacks: () -> CriteriaTreeCallbacks,
    private val onSplitResult: (SplitResult) -> Unit,
) {
    fun addSub(parentId: String, newId: String, defaultName: String) {
        request(describeSplit = CriterionSplit::AddSub) { criteria, collapsedIds ->
            val mainIndex = criteria.indexOfFirst { it.id == parentId }
            if (mainIndex < 0) {
                null
            } else {
                CriteriaEditResult(
                    updatedCriteria = CriteriaTreeOperations.addSubCriterion(criteria, mainIndex, newId, defaultName),
                    updatedCollapsedIds = collapsedIds,
                )
            }
        }
    }

    fun drop(drop: CriteriaDrop) {
        val targetMainId = getLatestCriteria().getOrNull(drop.target.toMainIndex)?.id ?: return
        request(describeSplit = { CriterionSplit.MoveSub(it, movedName = nameOfSub(drop.drag.criterionId)) }) { criteria, collapsedIds ->
            val mainIndex = criteria.indexOfFirst { it.id == targetMainId }
            applyCriteriaDrop(criteria, collapsedIds, drop.drag, drop.target.withMainIndex(mainIndex))
        }
    }

    private fun request(describeSplit: (Criterion) -> CriterionSplit, edit: CriteriaEdit) {
        val criteria = getLatestCriteria()
        val result = edit(criteria, state.collapsedIds) ?: return
        val splitLeaf = findSplitLeaf(before = criteria, after = result.updatedCriteria)
        val isAsked = splitLeaf != null &&
            getLatestCallbacks().confirmSplit?.invoke(describeSplit(splitLeaf)) { splitConfirmed(splitLeaf.id, edit) } == true
        if (!isAsked) {
            state.collapsedIds = result.updatedCollapsedIds
            getLatestCallbacks().onCriteriaChange(result.updatedCriteria)
        }
    }

    /**
     * Makes the edit again on the newest criteria: letters typed just before the tap can arrive while the question is
     * open. A second tap or a criterion that is gone meanwhile splits nothing, so nothing happens.
     */
    private fun splitConfirmed(criterionId: String, edit: CriteriaEdit) {
        val criteria = getLatestCriteria()
        val collapsedIds = state.collapsedIds
        val result = edit(criteria, collapsedIds) ?: return
        val splitLeaf = findSplitLeaf(before = criteria, after = result.updatedCriteria)?.takeIf { it.id == criterionId } ?: return
        onSplitResult(
            SplitResult(
                splitCriterion = splitLeaf,
                updatedCriteria = result.updatedCriteria,
                updatedCollapsedIds = result.updatedCollapsedIds,
                previousCriteria = criteria,
                previousCollapsedIds = collapsedIds,
            ),
        )
    }

    private fun nameOfSub(subId: String): String =
        getLatestCriteria().firstNotNullOfOrNull { main -> main.subCriteria.firstOrNull { it.id == subId } }?.name.orEmpty()
}

/**
 * The criterion that is a leaf in [before] and still exists in [after], but no longer as a leaf. A deleted criterion is
 * not reported: delete has its own question, so nobody is asked twice.
 */
internal fun findSplitLeaf(before: List<Criterion>, after: List<Criterion>): Criterion? {
    val parentIds = after.filterNot { it.isLeaf }.map { it.id }.toSet()
    return before.firstOrNull { it.isLeaf && it.id in parentIds }
}
