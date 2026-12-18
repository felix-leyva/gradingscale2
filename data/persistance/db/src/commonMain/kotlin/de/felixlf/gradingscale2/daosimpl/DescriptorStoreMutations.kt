package de.felixlf.gradingscale2.daosimpl

import arrow.core.Option
import arrow.core.raise.option
import de.felixlf.gradingscale2.entities.models.rubric.Descriptor
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.store.RubricStoreData
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.toPersistentList

/**
 * Pure descriptor transforms for the KStore backend, mirroring the SQL `descriptor` table semantics:
 * one row per (criterion, level), last write wins, ordered by criterion then level, leaf criteria only.
 */
internal object DescriptorStoreMutations {
    private val descriptorOrder = compareBy(Descriptor::criterionId, Descriptor::levelKey)

    fun canonicalize(
        rubricId: String,
        descriptors: List<Descriptor>,
        validLeafIds: Set<String>,
    ): PersistentList<Descriptor> =
        descriptors
            .filter { it.criterionId in validLeafIds }
            .map { it.copy(rubricId = rubricId) }
            .associateBy { DescriptorKey(it.criterionId, it.levelKey) }
            .values
            .sortedWith(descriptorOrder)
            .toPersistentList()

    /** `None` if any descriptor targets an unknown rubric or a non-leaf criterion; then nothing is merged. */
    fun upsertDescriptors(
        current: RubricStoreData,
        descriptors: List<Descriptor>,
    ): Option<RubricStoreData> = option {
        val incomingByRubric = descriptors.groupBy { it.rubricId }
        ensure(incomingByRubric.all { (rubricId, incoming) -> targetsLeafCriteriaOf(current, rubricId, incoming) })
        current.copy(
            rubrics = current.rubrics
                .map { rubric -> mergeDescriptors(rubric, incomingByRubric[rubric.id].orEmpty()) }
                .toPersistentList(),
        )
    }

    /** Returns [current] itself when nothing matches so the store can skip the write. */
    fun deleteDescriptorsForCriterion(
        current: RubricStoreData,
        rubricId: String,
        criterionId: String,
    ): RubricStoreData {
        val hasMatching = current.rubrics
            .firstOrNull { it.id == rubricId }
            ?.descriptors
            ?.any { it.criterionId == criterionId } == true
        if (!hasMatching) return current
        return current.copy(
            rubrics = current.rubrics.map { rubric ->
                if (rubric.id == rubricId) {
                    rubric.copy(descriptors = rubric.descriptors.filterNot { it.criterionId == criterionId }.toPersistentList())
                } else {
                    rubric
                }
            }.toPersistentList(),
        )
    }

    private fun targetsLeafCriteriaOf(
        current: RubricStoreData,
        rubricId: String,
        incoming: List<Descriptor>,
    ): Boolean {
        val rubric = current.rubrics.firstOrNull { it.id == rubricId } ?: return false
        return incoming.all { it.criterionId in rubric.leafCriterionIds }
    }

    private fun mergeDescriptors(
        rubric: Rubric,
        incoming: List<Descriptor>,
    ): Rubric {
        if (incoming.isEmpty()) return rubric
        return rubric.copy(
            descriptors = canonicalize(
                rubricId = rubric.id,
                descriptors = rubric.descriptors + incoming,
                validLeafIds = rubric.leafCriterionIds,
            ),
        )
    }
}
