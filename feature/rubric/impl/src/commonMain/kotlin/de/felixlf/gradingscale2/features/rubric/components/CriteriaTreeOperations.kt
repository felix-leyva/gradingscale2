package de.felixlf.gradingscale2.features.rubric.components

import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.rubric.WeightMath
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList

/**
 * Pure criteria-tree edits. Weights stay exact `0.0..1.0` fractions straight from [WeightMath] (no
 * integer rounding), so an even split such as thirds keeps sibling sums within [WeightMath.EPSILON]
 * of `1.0` and passes the `Criterion`/`Rubric` invariants; percent text is formatted only in the UI.
 */
internal object CriteriaTreeOperations {

    fun addMainCriterion(
        criteria: PersistentList<Criterion>,
        newId: String,
        defaultName: String,
    ): PersistentList<Criterion> {
        val updatedWeights = WeightMath.makeRoom(criteria.map { it.weight })
        val existingUpdated = criteria.mapIndexed { index, criterion ->
            criterion.copy(weight = updatedWeights[index])
        }
        val newCriterion = Criterion(
            id = newId,
            name = defaultName,
            weight = updatedWeights.last(),
        )
        return (existingUpdated + newCriterion).toPersistentList()
    }

    fun addSubCriterion(
        criteria: PersistentList<Criterion>,
        mainIndex: Int,
        newId: String,
        defaultName: String,
    ): PersistentList<Criterion> {
        if (mainIndex !in criteria.indices) return criteria
        val parent = criteria[mainIndex]
        val updatedWeights = WeightMath.makeRoom(parent.subCriteria.map { it.weight })
        val existingUpdated = parent.subCriteria.mapIndexed { index, sub ->
            sub.copy(weight = updatedWeights[index])
        }
        val newSub = Criterion(
            id = newId,
            name = defaultName,
            weight = updatedWeights.last(),
        )
        val updatedParent = parent.copy(
            subCriteria = (existingUpdated + newSub).toPersistentList(),
        )
        return criteria.replacingAt(mainIndex, updatedParent)
    }

    fun renameMainCriterion(
        criteria: PersistentList<Criterion>,
        mainIndex: Int,
        name: String,
    ): PersistentList<Criterion> {
        if (mainIndex !in criteria.indices) return criteria
        val target = criteria[mainIndex]
        if (target.name == name) return criteria
        return criteria.replacingAt(mainIndex, target.copy(name = name))
    }

    fun renameSubCriterion(
        criteria: PersistentList<Criterion>,
        mainIndex: Int,
        subIndex: Int,
        name: String,
    ): PersistentList<Criterion> {
        if (mainIndex !in criteria.indices) return criteria
        val parent = criteria[mainIndex]
        if (subIndex !in parent.subCriteria.indices) return criteria
        val target = parent.subCriteria[subIndex]
        if (target.name == name) return criteria
        val updatedSubs = parent.subCriteria.replacingAt(subIndex, target.copy(name = name))
        return criteria.replacingAt(mainIndex, parent.copy(subCriteria = updatedSubs))
    }

    fun deleteMainCriterion(
        criteria: PersistentList<Criterion>,
        mainIndex: Int,
    ): PersistentList<Criterion> {
        if (mainIndex !in criteria.indices) return criteria
        val remaining = criteria.removingAt(mainIndex)
        if (remaining.isEmpty()) return remaining
        return rescaleSiblings(remaining)
    }

    fun deleteSubCriterion(
        criteria: PersistentList<Criterion>,
        mainIndex: Int,
        subIndex: Int,
    ): PersistentList<Criterion> {
        if (mainIndex !in criteria.indices) return criteria
        val parent = criteria[mainIndex]
        if (subIndex !in parent.subCriteria.indices) return criteria
        val remainingSubs = parent.subCriteria.removingAt(subIndex)
        val updatedSubs = if (remainingSubs.isEmpty()) {
            persistentListOf()
        } else {
            rescaleSiblings(remainingSubs)
        }
        return criteria.replacingAt(mainIndex, parent.copy(subCriteria = updatedSubs))
    }

    fun deleteByTarget(
        criteria: PersistentList<Criterion>,
        target: CriterionDeleteTarget,
    ): PersistentList<Criterion>? {
        val parentId = target.parentCriterionId
        if (parentId == null) {
            val mainIndex = criteria.indexOfFirst { it.id == target.criterion.id }
            return if (mainIndex < 0) null else deleteMainCriterion(criteria, mainIndex)
        }
        val mainIndex = criteria.indexOfFirst { it.id == parentId }
        if (mainIndex < 0) return null
        val subIndex = criteria[mainIndex].subCriteria.indexOfFirst { it.id == target.criterion.id }
        return if (subIndex < 0) null else deleteSubCriterion(criteria, mainIndex, subIndex)
    }

    fun moveMainCriterion(
        criteria: PersistentList<Criterion>,
        fromIndex: Int,
        toIndex: Int,
    ): PersistentList<Criterion> {
        if (fromIndex !in criteria.indices || toIndex !in criteria.indices || fromIndex == toIndex) {
            return criteria
        }
        return criteria.moveItem(fromIndex, toIndex)
    }

    fun moveSubCriterion(
        criteria: PersistentList<Criterion>,
        fromMainIndex: Int,
        fromSubIndex: Int,
        toMainIndex: Int,
        toSubIndex: Int,
    ): PersistentList<Criterion> {
        if (fromMainIndex !in criteria.indices || toMainIndex !in criteria.indices) return criteria
        val sourceParent = criteria[fromMainIndex]
        if (fromSubIndex !in sourceParent.subCriteria.indices) return criteria

        return if (fromMainIndex == toMainIndex) {
            reorderSubWithinSameParent(criteria, fromMainIndex, fromSubIndex, toSubIndex)
        } else {
            moveSubAcrossParents(criteria, fromMainIndex, fromSubIndex, toMainIndex, toSubIndex)
        }
    }

    private fun reorderSubWithinSameParent(
        criteria: PersistentList<Criterion>,
        mainIndex: Int,
        fromSubIndex: Int,
        toSubIndex: Int,
    ): PersistentList<Criterion> {
        val parent = criteria[mainIndex]
        val clampedTarget = toSubIndex.coerceIn(0, parent.subCriteria.lastIndex)
        if (fromSubIndex == clampedTarget) return criteria
        return criteria.replacingAt(
            mainIndex,
            parent.copy(subCriteria = parent.subCriteria.moveItem(fromSubIndex, clampedTarget)),
        )
    }

    private fun moveSubAcrossParents(
        criteria: PersistentList<Criterion>,
        fromMainIndex: Int,
        fromSubIndex: Int,
        toMainIndex: Int,
        toSubIndex: Int,
    ): PersistentList<Criterion> {
        val sourceParent = criteria[fromMainIndex]
        val targetParent = criteria[toMainIndex]
        val moved = sourceParent.subCriteria[fromSubIndex]
        val remainingSource = sourceParent.subCriteria.removingAt(fromSubIndex)
        val sourceRescaled = if (remainingSource.isEmpty()) {
            persistentListOf()
        } else {
            rescaleSiblings(remainingSource)
        }
        val targetWithMoved = targetParent.subCriteria.insertAt(
            index = toSubIndex.coerceIn(0, targetParent.subCriteria.size),
            item = moved,
        )
        return criteria
            .replacingAt(fromMainIndex, sourceParent.copy(subCriteria = sourceRescaled))
            .replacingAt(toMainIndex, targetParent.copy(subCriteria = rescaleSiblings(targetWithMoved)))
    }

    private fun rescaleSiblings(siblings: ImmutableList<Criterion>): PersistentList<Criterion> {
        val rescaledWeights = WeightMath.fill(siblings.map { it.weight })
        return siblings.mapIndexed { index, criterion ->
            criterion.copy(weight = rescaledWeights[index])
        }.toPersistentList()
    }

    private fun <T> PersistentList<T>.moveItem(
        fromIndex: Int,
        toIndex: Int,
    ): PersistentList<T> = removingAt(fromIndex).insertAt(index = toIndex, item = this[fromIndex])

    private fun <T> PersistentList<T>.insertAt(
        index: Int,
        item: T,
    ): PersistentList<T> = (subList(0, index) + item + subList(index, size)).toPersistentList()
}
