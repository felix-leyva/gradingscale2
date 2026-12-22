package de.felixlf.gradingscale2.daosimpl

import arrow.core.None
import arrow.core.Option
import arrow.core.Some
import arrow.core.raise.option
import de.felixlf.gradingscale2.entities.daos.EvaluationDao
import de.felixlf.gradingscale2.entities.daos.rubric.EvaluationStructureValidator
import de.felixlf.gradingscale2.entities.models.rubric.Evaluation
import de.felixlf.gradingscale2.store.RubricStore
import de.felixlf.gradingscale2.store.RubricStoreData
import de.felixlf.gradingscale2.store.StoredEvaluation
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

internal class EvaluationDaoStoreImpl(
    private val rubricStore: RubricStore,
) : EvaluationDao {
    override fun getAllEvaluations(): Flow<ImmutableList<Evaluation>> =
        rubricStore.data
            .map { data -> EvaluationStoreReader.evaluations(data) { true } }
            .distinctUntilChanged()

    override fun getEvaluationsByRubricId(rubricId: String): Flow<ImmutableList<Evaluation>> =
        rubricStore.data
            .map { data -> EvaluationStoreReader.evaluations(data) { it.rubricId == rubricId } }
            .distinctUntilChanged()

    override fun getEvaluationById(id: String): Flow<Evaluation?> =
        rubricStore.data
            .map { data -> EvaluationStoreReader.evaluations(data) { it.id == id }.firstOrNull() }
            .distinctUntilChanged()

    override suspend fun upsertEvaluation(evaluation: Evaluation): Option<Unit> {
        if (!EvaluationStructureValidator.isValid(evaluation)) return None
        return rubricStore.update { current ->
            option {
                ensure(current.rubrics.any { it.id == evaluation.rubricId })
                val existing = current.evaluations.firstOrNull { it.id == evaluation.id }
                if (existing == null) insertWithRoster(current, evaluation).bind() else updateDetails(current, existing, evaluation).bind()
            }
        }
    }

    override suspend fun renameEvaluation(evaluationId: String, name: String): Option<Unit> =
        rubricStore.update { current ->
            option {
                ensure(current.evaluations.any { it.id == evaluationId })
                current.copy(
                    evaluations = current.evaluations.map { if (it.id == evaluationId) it.copy(name = name) else it }.toPersistentList(),
                )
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

    private fun insertWithRoster(current: RubricStoreData, evaluation: Evaluation): Option<RubricStoreData> {
        val schoolClass = current.classes.firstOrNull { it.id == evaluation.classId } ?: return None
        return Some(current.copy(evaluations = current.evaluations.add(RosterStoreMutations.newEvaluation(evaluation, schoolClass))))
    }

    /** Name and rubric only: the class owns the roster, and moving to another class is not offered (§10.2). */
    private fun updateDetails(
        current: RubricStoreData,
        existing: StoredEvaluation,
        evaluation: Evaluation,
    ): Option<RubricStoreData> {
        if (existing.classId != evaluation.classId) return None
        val updated = existing.copy(rubricId = evaluation.rubricId, name = evaluation.name)
        // Grades reference the old rubric's criteria, so they cannot survive a rubric switch.
        val grades = if (existing.rubricId == evaluation.rubricId) {
            current.criterionGrades
        } else {
            current.criterionGrades.filterNot { it.evaluationId == evaluation.id }.toPersistentList()
        }
        return Some(
            current.copy(
                evaluations = current.evaluations.map { if (it.id == evaluation.id) updated else it }.toPersistentList(),
                criterionGrades = grades,
            ),
        )
    }
}
