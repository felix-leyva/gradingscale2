package de.felixlf.gradingscale2.features.rubric.components

import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.PersistentSet

internal fun executeCriteriaDelete(
    currentCriteria: PersistentList<Criterion>,
    currentCollapsedIds: PersistentSet<String>,
    target: CriterionDeleteTarget,
): DeleteResult? {
    val freshTarget = CriteriaTreeLookup.findTargetById(currentCriteria, target) ?: return null
    val updatedCriteria = CriteriaTreeOperations.deleteByTarget(currentCriteria, freshTarget) ?: return null
    val prunedCurrentCollapsed = CriteriaTreeLookup.pruneCollapsedIds(currentCollapsedIds, currentCriteria)
    val updatedCollapsedIds = CriteriaTreeLookup.pruneCollapsedIds(prunedCurrentCollapsed, updatedCriteria)
    return DeleteResult(
        updatedCriteria = updatedCriteria,
        updatedCollapsedIds = updatedCollapsedIds,
        snapshot = DeletedCriterionSnapshot(
            target = freshTarget,
            previousCriteria = currentCriteria,
            previousCollapsedIds = prunedCurrentCollapsed,
        ),
    )
}

internal fun requestCriteriaDelete(
    target: CriterionDeleteTarget,
    confirmDelete: ((target: CriterionDeleteTarget, proceed: () -> Unit) -> Unit)?,
    getLatestCriteria: () -> PersistentList<Criterion>,
    getLatestCollapsedIds: () -> PersistentSet<String>,
    onDeleted: (DeleteResult) -> Unit,
) {
    val proceed = {
        executeCriteriaDelete(
            currentCriteria = getLatestCriteria(),
            currentCollapsedIds = getLatestCollapsedIds(),
            target = target,
        )?.let(onDeleted)
        Unit
    }
    if (confirmDelete == null) {
        proceed()
    } else {
        confirmDelete(target, proceed)
    }
}
