package de.felixlf.gradingscale2.features.rubric.components

import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.PersistentSet

internal fun applyCriteriaDrop(
    criteria: PersistentList<Criterion>,
    collapsedIds: PersistentSet<String>,
    drag: ActiveCriteriaDrag,
    target: CriteriaDropTarget,
): CriteriaEditResult? = when {
    drag is ActiveCriteriaDrag.Main && target is CriteriaDropTarget.MoveMain ->
        applyMainDrop(criteria, collapsedIds, drag.criterionId, target.toMainIndex)
    drag is ActiveCriteriaDrag.Sub && target is CriteriaDropTarget.MoveSub ->
        applySubDrop(criteria, collapsedIds, drag.criterionId, target.toMainIndex, target.toSubIndex)
    else -> null
}

private fun applyMainDrop(
    criteria: PersistentList<Criterion>,
    collapsedIds: PersistentSet<String>,
    criterionId: String,
    toMainIndex: Int,
): CriteriaEditResult? {
    val currentMainIndex = criteria.indexOfFirst { it.id == criterionId }
    if (currentMainIndex < 0 || toMainIndex !in criteria.indices) return null
    val updatedCriteria = CriteriaTreeOperations.moveMainCriterion(
        criteria = criteria,
        fromIndex = currentMainIndex,
        toIndex = toMainIndex,
    )
    return CriteriaEditResult(
        updatedCriteria = updatedCriteria,
        updatedCollapsedIds = CriteriaTreeLookup.pruneCollapsedIds(collapsedIds, updatedCriteria),
    )
}

private fun applySubDrop(
    criteria: PersistentList<Criterion>,
    collapsedIds: PersistentSet<String>,
    criterionId: String,
    toMainIndex: Int,
    toSubIndex: Int,
): CriteriaEditResult? {
    val location = CriteriaTreeLookup.findSubLocation(criteria, criterionId) ?: return null
    if (toMainIndex !in criteria.indices) return null

    val targetParentId = criteria[toMainIndex].id
    val expandedCollapsedIds = if (targetParentId in collapsedIds) {
        collapsedIds.removing(targetParentId)
    } else {
        collapsedIds
    }
    val updatedCriteria = CriteriaTreeOperations.moveSubCriterion(
        criteria = criteria,
        fromMainIndex = location.mainIndex,
        fromSubIndex = location.subIndex,
        toMainIndex = toMainIndex,
        toSubIndex = toSubIndex,
    )
    return CriteriaEditResult(
        updatedCriteria = updatedCriteria,
        updatedCollapsedIds = CriteriaTreeLookup.pruneCollapsedIds(expandedCollapsedIds, updatedCriteria),
    )
}
