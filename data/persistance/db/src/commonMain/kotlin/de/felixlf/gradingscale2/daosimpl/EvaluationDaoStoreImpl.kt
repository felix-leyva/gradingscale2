package de.felixlf.gradingscale2.daosimpl

import arrow.core.None
import arrow.core.Option
import arrow.core.Some
import de.felixlf.gradingscale2.entities.daos.EvaluationDao
import de.felixlf.gradingscale2.entities.daos.rubric.EvaluationStructureValidator
import de.felixlf.gradingscale2.entities.models.rubric.Evaluation
import de.felixlf.gradingscale2.store.RubricStore
import de.felixlf.gradingscale2.store.RubricStoreData
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

internal class EvaluationDaoStoreImpl(
    private val rubricStore: RubricStore,
) : EvaluationDao {
    override fun getAllEvaluations(): Flow<ImmutableList<Evaluation>> =
        rubricStore.data
            .map { it.evaluations }
            .distinctUntilChanged()

    override fun getEvaluationsByRubricId(rubricId: String): Flow<ImmutableList<Evaluation>> =
        rubricStore.data
            .map { data -> data.evaluations.filter { it.rubricId == rubricId }.toImmutableList() }
            .distinctUntilChanged()

    override fun getEvaluationById(id: String): Flow<Evaluation?> =
        rubricStore.data
            .map { data -> data.evaluations.firstOrNull { it.id == id } }
            .distinctUntilChanged()

    override suspend fun upsertEvaluation(evaluation: Evaluation): Option<Unit> {
        if (!EvaluationStructureValidator.isValid(evaluation)) return None
        return rubricStore.update { current ->
            if (current.rubrics.none { it.id == evaluation.rubricId }) None else Some(applyEvaluationUpsert(current, evaluation))
        }
    }

    /** `None` when no evaluation has [evaluationId], matching the SQL backend's "0 rows deleted" result. */
    override suspend fun deleteEvaluation(evaluationId: String): Option<Unit> =
        rubricStore.update { current ->
            if (current.evaluations.none { it.id == evaluationId }) None else Some(removeEvaluationWithGrades(current, evaluationId))
        }

    private fun removeEvaluationWithGrades(
        current: RubricStoreData,
        evaluationId: String,
    ): RubricStoreData =
        current.copy(
            evaluations = current.evaluations.filterNot { it.id == evaluationId }.toPersistentList(),
            criterionGrades = current.criterionGrades.filterNot { it.evaluationId == evaluationId }.toPersistentList(),
        )

    private fun applyEvaluationUpsert(
        current: RubricStoreData,
        evaluation: Evaluation,
    ): RubricStoreData {
        val existing = current.evaluations.firstOrNull { it.id == evaluation.id }
        val updatedEvaluations = if (existing != null) {
            current.evaluations.map { item ->
                if (item.id == evaluation.id) evaluation else item
            }
        } else {
            current.evaluations + evaluation
        }.toPersistentList()

        val updatedGrades = when {
            existing == null -> current.criterionGrades
            existing.rubricId != evaluation.rubricId ->
                current.criterionGrades.filterNot { it.evaluationId == evaluation.id }.toPersistentList()
            else -> {
                val keptStudentIds = evaluation.students.map { it.id }.toSet()
                val removedStudentIds = existing.students.map { it.id }.toSet() - keptStudentIds
                if (removedStudentIds.isEmpty()) {
                    current.criterionGrades
                } else {
                    current.criterionGrades
                        .filterNot { it.evaluationId == evaluation.id && it.studentId in removedStudentIds }
                        .toPersistentList()
                }
            }
        }

        return current.copy(
            evaluations = updatedEvaluations,
            criterionGrades = updatedGrades,
        )
    }
}
