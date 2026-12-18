package de.felixlf.gradingscale2.entities.daos.rubric

import app.cash.sqldelight.async.coroutines.awaitAsOneOrNull
import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToList
import arrow.core.None
import arrow.core.Option
import de.felixlf.gradingscale2.RubricQueries
import de.felixlf.gradingscale2.entities.daos.EvaluationDao
import de.felixlf.gradingscale2.entities.models.rubric.Evaluation
import de.felixlf.gradingscale2.entities.util.DispatcherProvider
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

internal class EvaluationDaoImpl(
    private val rubricQueries: RubricQueries,
    private val dispatcherProvider: DispatcherProvider,
    private val mapper: EvaluationDbMapper,
) : EvaluationDao {
    override fun getAllEvaluations(): Flow<ImmutableList<Evaluation>> =
        rubricQueries.selectAllEvaluationsWithStudents()
            .asFlow()
            .mapToList(dispatcherProvider.io)
            .map(mapper::fromAllEvaluationRows)
            .flowOn(dispatcherProvider.io)
            .distinctUntilChanged()

    override fun getEvaluationsByRubricId(rubricId: String): Flow<ImmutableList<Evaluation>> =
        rubricQueries.selectEvaluationsByRubricIdWithStudents(rubricId)
            .asFlow()
            .mapToList(dispatcherProvider.io)
            .map(mapper::fromRubricEvaluationRows)
            .flowOn(dispatcherProvider.io)
            .distinctUntilChanged()

    override fun getEvaluationById(id: String): Flow<Evaluation?> =
        rubricQueries.selectEvaluationByIdWithStudents(id)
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
                    clearGradesIfRubricChanged(evaluation)
                    upsertEvaluationRow(evaluation)
                    syncEvaluationStudents(evaluation)
                    true
                }
            }.filter { written -> written }.map {}
        }
    }

    override suspend fun deleteEvaluation(evaluationId: String): Option<Unit> =
        withContext(dispatcherProvider.io) {
            Option.catch {
                rubricQueries.transactionWithResult {
                    rubricQueries.deleteGradesForEvaluation(evaluationId)
                    rubricQueries.deleteStudentsByEvaluationId(evaluationId)
                    rubricQueries.deleteEvaluationById(evaluationId)
                }
            }.filter { deletedRows -> deletedRows > 0L }.map {}
        }

    private suspend fun rubricExists(rubricId: String): Boolean =
        rubricQueries.selectRubricById(rubricId).awaitAsOneOrNull() != null

    /** Grades reference the old rubric's criteria, so they cannot survive a rubric switch. */
    private suspend fun clearGradesIfRubricChanged(evaluation: Evaluation) {
        val previousRubricId = rubricQueries.selectRubricIdForEvaluation(evaluation.id).awaitAsOneOrNull()
        if (previousRubricId != null && previousRubricId != evaluation.rubricId) {
            rubricQueries.deleteGradesForEvaluation(evaluation.id)
        }
    }

    private suspend fun upsertEvaluationRow(evaluation: Evaluation) {
        val updatedRows = rubricQueries.updateEvaluation(
            rubric_id = evaluation.rubricId,
            name = evaluation.name,
            group_name = evaluation.groupName,
            id = evaluation.id,
        )
        if (updatedRows == 0L) {
            rubricQueries.insertEvaluation(
                id = evaluation.id,
                rubric_id = evaluation.rubricId,
                name = evaluation.name,
                group_name = evaluation.groupName,
            )
        }
    }

    private suspend fun syncEvaluationStudents(evaluation: Evaluation) {
        val keptStudentIds = evaluation.students.map { it.id }
        if (keptStudentIds.isEmpty()) {
            rubricQueries.deleteGradesForEvaluation(evaluation.id)
            rubricQueries.deleteStudentsByEvaluationId(evaluation.id)
        } else {
            rubricQueries.deleteGradesForEvaluationExcludingStudents(
                evaluation_id = evaluation.id,
                student_id = keptStudentIds,
            )
            rubricQueries.deleteStudentsByEvaluationIdExcludingIds(
                evaluation_id = evaluation.id,
                student_id = keptStudentIds,
            )
        }

        evaluation.students.forEachIndexed { index, student ->
            val updatedStudentRows = rubricQueries.updateEvaluationStudent(
                name = student.name,
                position = index.toLong(),
                evaluation_id = evaluation.id,
                student_id = student.id,
            )
            if (updatedStudentRows == 0L) {
                rubricQueries.insertEvaluationStudent(
                    evaluation_id = evaluation.id,
                    student_id = student.id,
                    name = student.name,
                    position = index.toLong(),
                )
            }
        }
    }
}
