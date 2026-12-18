package de.felixlf.gradingscale2.daosimpl

import arrow.core.Option
import arrow.core.Some
import de.felixlf.gradingscale2.entities.daos.RubricDao
import de.felixlf.gradingscale2.entities.models.rubric.Descriptor
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.store.RubricStore
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

internal class RubricDaoStoreImpl(
    private val rubricStore: RubricStore,
) : RubricDao {
    override fun getRubrics(): Flow<ImmutableList<Rubric>> =
        rubricStore.data
            .map { it.rubrics }
            .distinctUntilChanged()

    override fun getRubricById(id: String): Flow<Rubric?> =
        rubricStore.data
            .map { data -> data.rubrics.firstOrNull { it.id == id } }
            .distinctUntilChanged()

    override suspend fun upsertRubric(rubric: Rubric): Option<Unit> =
        rubricStore.update { current -> RubricStoreMutations.upsertRubric(current, rubric) }

    override suspend fun deleteRubric(rubricId: String): Option<Unit> =
        rubricStore.update { current -> RubricStoreMutations.deleteRubric(current, rubricId) }

    override fun getDescriptorsForRubric(rubricId: String): Flow<ImmutableList<Descriptor>> =
        rubricStore.data
            .map { data -> data.rubrics.firstOrNull { it.id == rubricId }?.descriptors ?: persistentListOf() }
            .distinctUntilChanged()

    override suspend fun upsertDescriptor(descriptor: Descriptor): Option<Unit> =
        upsertDescriptors(listOf(descriptor))

    override suspend fun upsertDescriptors(descriptors: List<Descriptor>): Option<Unit> {
        if (descriptors.isEmpty()) return Some(Unit)
        return rubricStore.update { current -> DescriptorStoreMutations.upsertDescriptors(current, descriptors) }
    }

    override suspend fun deleteDescriptorsForCriterion(
        rubricId: String,
        criterionId: String,
    ): Option<Unit> =
        rubricStore.update { current ->
            Some(DescriptorStoreMutations.deleteDescriptorsForCriterion(current, rubricId, criterionId))
        }
}
