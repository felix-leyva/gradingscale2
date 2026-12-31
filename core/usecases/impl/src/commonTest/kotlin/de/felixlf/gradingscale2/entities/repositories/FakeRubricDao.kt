package de.felixlf.gradingscale2.entities.repositories

import arrow.core.Either
import arrow.core.Option
import arrow.core.raise.either
import arrow.core.raise.ensure
import arrow.core.raise.option
import de.felixlf.gradingscale2.entities.daos.RubricDao
import de.felixlf.gradingscale2.entities.models.rubric.DeleteRubricError
import de.felixlf.gradingscale2.entities.models.rubric.Descriptor
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

internal class FakeRubricDao(
    private val state: FakeRubricStateHolder,
) : RubricDao {
    override fun getRubrics(): Flow<ImmutableList<Rubric>> =
        state.snapshot.map { it.rubrics }.distinctUntilChanged()

    override fun getRubricById(id: String): Flow<Rubric?> =
        state.snapshot.map { snap -> snap.rubrics.firstOrNull { it.id == id } }.distinctUntilChanged()

    override suspend fun upsertRubric(rubric: Rubric): Option<Unit> = option {
        ensure(!state.shouldFail)
        val keptAllIds = rubric.allCriterionIds
        val keptLeafIds = rubric.leafCriterionIds
        val otherCriterionIds = state.snapshot.value.rubrics
            .filter { it.id != rubric.id }
            .flatMap { it.allCriterionIds }
            .toSet()
        ensure(keptAllIds.none { it in otherCriterionIds })

        val normalized = rubric.copy(
            descriptors = state.canonicalizeDescriptors(
                rubricId = rubric.id,
                descriptors = rubric.descriptors,
                validLeafIds = keptLeafIds,
            ),
        )

        state.snapshot.update { current ->
            val previous = current.rubrics.firstOrNull { it.id == normalized.id }
            val removedOrNonLeafIds = previous
                ?.let { it.allCriterionIds - keptLeafIds }
                .orEmpty()
            val updatedRubrics = if (previous != null) {
                current.rubrics.map { if (it.id == normalized.id) normalized else it }.toImmutableList()
            } else {
                (current.rubrics + normalized).toImmutableList()
            }
            val updatedGrades = if (removedOrNonLeafIds.isEmpty()) {
                current.grades
            } else {
                current.grades.filterNot { it.criterionId in removedOrNonLeafIds }.toImmutableList()
            }
            current.copy(rubrics = updatedRubrics, grades = updatedGrades)
        }
    }

    override suspend fun deleteRubric(rubricId: String): Either<DeleteRubricError, Unit> = either {
        ensure(!state.shouldFail) { DeleteRubricError.WriteFailed }
        val evaluationCount = state.snapshot.value.evaluations.count { it.rubricId == rubricId }
        ensure(evaluationCount == 0) { DeleteRubricError.UsedByEvaluations(evaluationCount) }
        state.snapshot.update { current ->
            val removedCriterionIds = current.rubrics.filter { it.id == rubricId }.flatMap { it.allCriterionIds }.toSet()
            current.copy(
                rubrics = current.rubrics.filterNot { it.id == rubricId }.toImmutableList(),
                grades = current.grades.filterNot { it.criterionId in removedCriterionIds }.toImmutableList(),
            )
        }
    }

    override fun getDescriptorsForRubric(rubricId: String): Flow<ImmutableList<Descriptor>> =
        state.snapshot
            .map { snap -> snap.rubrics.firstOrNull { it.id == rubricId }?.descriptors ?: persistentListOf() }
            .distinctUntilChanged()

    override suspend fun upsertDescriptor(descriptor: Descriptor): Option<Unit> =
        upsertDescriptors(listOf(descriptor))

    override suspend fun upsertDescriptors(descriptors: List<Descriptor>): Option<Unit> = option {
        ensure(!state.shouldFail)
        if (descriptors.isEmpty()) return@option
        val currentRubrics = state.snapshot.value.rubrics
        val byRubric = descriptors.groupBy { it.rubricId }
        byRubric.forEach { (rubricId, items) ->
            val rubric = currentRubrics.firstOrNull { it.id == rubricId }
            ensure(rubric != null)
            val leafIds = rubric.leafCriterionIds
            items.forEach { ensure(it.criterionId in leafIds) }
        }
        state.snapshot.update { current ->
            current.copy(
                rubrics = current.rubrics.map { rubric ->
                    val incoming = byRubric[rubric.id].orEmpty()
                    if (incoming.isEmpty()) {
                        rubric
                    } else {
                        rubric.copy(
                            descriptors = state.canonicalizeDescriptors(
                                rubricId = rubric.id,
                                descriptors = rubric.descriptors + incoming,
                                validLeafIds = rubric.leafCriterionIds,
                            ),
                        )
                    }
                }.toImmutableList(),
            )
        }
    }

    override suspend fun deleteDescriptorsForCriterion(
        rubricId: String,
        criterionId: String,
    ): Option<Unit> = option {
        ensure(!state.shouldFail)
        state.snapshot.update { current ->
            current.copy(
                rubrics = current.rubrics.map { rubric ->
                    if (rubric.id == rubricId) {
                        rubric.copy(
                            descriptors = rubric.descriptors
                                .filterNot { it.criterionId == criterionId }
                                .toPersistentList(),
                        )
                    } else {
                        rubric
                    }
                }.toImmutableList(),
            )
        }
    }
}
