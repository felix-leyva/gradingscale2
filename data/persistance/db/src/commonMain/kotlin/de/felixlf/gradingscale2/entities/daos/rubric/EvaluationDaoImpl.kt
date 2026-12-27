package de.felixlf.gradingscale2.entities.daos.rubric

import app.cash.sqldelight.async.coroutines.awaitAsOneOrNull
import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToList
import arrow.core.None
import arrow.core.Option
import de.felixlf.gradingscale2.RubricQueries
import de.felixlf.gradingscale2.entities.daos.EvaluationDao
import de.felixlf.gradingscale2.entities.models.rubric.Evaluation
import de.felixlf.gradingscale2.entities.sync.store.SyncTraces
import de.felixlf.gradingscale2.entities.util.DispatcherProvider
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

internal class EvaluationDaoImpl(
    private val rubricQueries: RubricQueries,
    private val rosterSync: RosterSyncSql,
    private val dispatcherProvider: DispatcherProvider,
    private val mapper: EvaluationDbMapper,
    private val syncTraces: SyncTraces,
) : EvaluationDao {
    override fun getAllEvaluations(): Flow<ImmutableList<Evaluation>> =
        rubricQueries.selectAllEvaluationsWithStudents(::EvaluationJoinRow)
            .asFlow()
            .mapToList(dispatcherProvider.io)
            .map(mapper::fromEvaluationRows)
            .flowOn(dispatcherProvider.io)
            .distinctUntilChanged()

    override fun getEvaluationsByRubricId(rubricId: String): Flow<ImmutableList<Evaluation>> =
        rubricQueries.selectEvaluationsByRubricIdWithStudents(rubricId, ::EvaluationJoinRow)
            .asFlow()
            .mapToList(dispatcherProvider.io)
            .map(mapper::fromEvaluationRows)
            .flowOn(dispatcherProvider.io)
            .distinctUntilChanged()

    override fun getEvaluationById(id: String): Flow<Evaluation?> =
        rubricQueries.selectEvaluationByIdWithStudents(id, ::EvaluationJoinRow)
            .asFlow()
            .mapToList(dispatcherProvider.io)
            .map(mapper::fromEvaluationByIdRows)
            .flowOn(dispatcherProvider.io)
            .distinctUntilChanged()

    override suspend fun upsertEvaluation(evaluation: Evaluation): Option<Unit> {
        if (!EvaluationStructureValidator.isValid(evaluation)) return None
        return withContext(dispatcherProvider.io) {
            Option.catch {
                rubricQueries.transactionWithResult {
                    if (!rubricExists(evaluation.rubricId)) rollback(false)
                    val storedClassId = rubricQueries.selectClassIdForEvaluation(evaluation.id).awaitAsOneOrNull()
                    when {
                        storedClassId == null -> if (!rosterSync.insertEvaluationWithRoster(evaluation)) rollback(false)
                        storedClassId != evaluation.classId -> rollback(false)
                        else -> updateDetails(evaluation)
                    }
                    true
                }
            }.filter { written -> written }.map {}
        }
    }

    override suspend fun renameEvaluation(evaluationId: String, name: String): Option<Unit> =
        withContext(dispatcherProvider.io) {
            Option.catch { rubricQueries.updateEvaluationName(name = name, id = evaluationId) }
                .filter { updatedRows -> updatedRows > 0L }
                .map {}
        }

    override suspend fun deleteEvaluation(evaluationId: String): Option<Unit> =
        withContext(dispatcherProvider.io) {
            Option.catch {
                rubricQueries.transactionWithResult {
                    rubricQueries.deleteGradesForEvaluation(evaluationId)
                    rubricQueries.deleteStudentsByEvaluationId(evaluationId)
                    rubricQueries.deleteEvaluationById(evaluationId).also { syncTraces.removeWithoutOwner() }
                }
            }.filter { deletedRows -> deletedRows > 0L }.map {}
        }

    private suspend fun rubricExists(rubricId: String): Boolean =
        rubricQueries.selectRubricById(rubricId).awaitAsOneOrNull() != null

    /** Grades reference the old rubric's criteria, so they cannot survive a rubric switch. */
    private suspend fun updateDetails(evaluation: Evaluation) {
        val previousRubricId = rubricQueries.selectRubricIdForEvaluation(evaluation.id).awaitAsOneOrNull()
        if (previousRubricId != evaluation.rubricId) rubricQueries.deleteGradesForEvaluation(evaluation.id)
        rubricQueries.updateEvaluation(rubric_id = evaluation.rubricId, name = evaluation.name, id = evaluation.id)
    }
}
