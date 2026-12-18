package de.felixlf.gradingscale2.features.rubric.components

import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.PersistentSet
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toPersistentSet

internal object CriteriaTreeLookup {

    fun findTargetById(
        criteria: PersistentList<Criterion>,
        target: CriterionDeleteTarget,
    ): CriterionDeleteTarget? {
        val parentId = target.parentCriterionId ?: return criteria
            .firstOrNull { it.id == target.criterion.id }
            ?.let { CriterionDeleteTarget(criterion = it) }

        val parent = criteria.firstOrNull { it.id == parentId } ?: return null
        val freshSub = parent.subCriteria.firstOrNull { it.id == target.criterion.id } ?: return null
        return CriterionDeleteTarget(criterion = freshSub, parentCriterionId = parentId)
    }

    fun findSubLocation(
        criteria: PersistentList<Criterion>,
        subCriterionId: String,
    ): SubCriterionLocation? = criteria.asSequence()
        .mapIndexedNotNull { mainIndex, main ->
            val subIndex = main.subCriteria.indexOfFirst { it.id == subCriterionId }
            if (subIndex >= 0) SubCriterionLocation(mainIndex, subIndex) else null
        }
        .firstOrNull()

    fun collapseAllIds(criteria: PersistentList<Criterion>): PersistentSet<String> =
        criteria.filter { it.subCriteria.isNotEmpty() }.map { it.id }.toPersistentSet()

    fun pruneCollapsedIds(
        collapsedIds: PersistentSet<String>,
        criteria: PersistentList<Criterion>,
    ): PersistentSet<String> {
        if (collapsedIds.isEmpty()) return persistentSetOf()
        val validIds = criteria.filter { it.subCriteria.isNotEmpty() }.map { it.id }.toSet()
        return collapsedIds.filter { it in validIds }.toPersistentSet()
    }
}
