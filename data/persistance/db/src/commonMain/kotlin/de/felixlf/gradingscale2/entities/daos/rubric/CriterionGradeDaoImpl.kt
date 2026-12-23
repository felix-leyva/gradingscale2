package de.felixlf.gradingscale2.entities.daos.rubric

import app.cash.sqldelight.Query
import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToList
import arrow.core.Option
import arrow.core.Some
import de.felixlf.gradingscale2.RubricQueries
import de.felixlf.gradingscale2.entities.daos.CriterionGradeDao
import de.felixlf.gradingscale2.entities.models.rubric.CriterionGrade
import de.felixlf.gradingscale2.entities.util.DispatcherProvider
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import de.felixlf.gradingscale2.Criterion_grade as DbCriterionGrade

internal class CriterionGradeDaoImpl(
    private val rubricQueries: RubricQueries,
    private val dispatcherProvider: DispatcherProvider,
    private val mapper: RubricDbMapper,
    private val referenceValidator: RubricSqlReferenceValidator,
) : CriterionGradeDao {
    override fun getGradesForEvaluation(evaluationId: String): Flow<ImmutableList<CriterionGrade>> =
        rubricQueries.selectGradesForEvaluation(evaluationId).observeGrades()

    /** The ids are sorted before they are cut, so the joined blocks keep the evaluation_id order of a single query. */
    override fun getGradesForEvaluations(evaluationIds: Collection<String>): Flow<ImmutableList<CriterionGrade>> {
        val idBlocks = evaluationIds.distinct().sorted().chunked(MAX_IDS_PER_QUERY)
        if (idBlocks.isEmpty()) return flowOf(persistentListOf())
        return combine(idBlocks.map { ids -> rubricQueries.selectGradesForEvaluations(ids).observeGrades() }) { blocks ->
            blocks.flatMap { it }.toImmutableList()
        }
    }

    override fun getGradesForStudent(
        evaluationId: String,
        studentId: String,
    ): Flow<ImmutableList<CriterionGrade>> =
        rubricQueries.selectGradesForStudent(
            evaluation_id = evaluationId,
            student_id = studentId,
        ).observeGrades()

    override fun getGradesForCriteria(criterionIds: Collection<String>): Flow<ImmutableList<CriterionGrade>> {
        val distinctIds = criterionIds.distinct()
        if (distinctIds.isEmpty()) return flowOf(persistentListOf())
        return rubricQueries.selectGradesForCriteria(distinctIds).observeGrades()
    }

    override suspend fun upsertCriterionGrade(grade: CriterionGrade): Option<Unit> =
        withContext(dispatcherProvider.io) {
            Option.catch {
                rubricQueries.transactionWithResult {
                    if (!referenceValidator.isValidGradeTarget(grade)) rollback(false)
                    rubricQueries.upsertCriterionGrade(
                        evaluation_id = grade.evaluationId,
                        student_id = grade.studentId,
                        criterion_id = grade.criterionId,
                        level_key = grade.levelKey,
                        exact_percent = grade.exactPercent,
                    )
                    true
                }
            }.filter { written -> written }.map {}
        }

    override suspend fun deleteCriterionGrade(
        evaluationId: String,
        studentId: String,
        criterionId: String,
    ): Option<Unit> =
        catchingWrite {
            rubricQueries.deleteCriterionGrade(
                evaluation_id = evaluationId,
                student_id = studentId,
                criterion_id = criterionId,
            )
        }

    override suspend fun deleteGradesForCriteria(criterionIds: Collection<String>): Option<Unit> {
        val distinctIds = criterionIds.distinct()
        if (distinctIds.isEmpty()) return Some(Unit)
        return catchingWrite { rubricQueries.deleteGradesForCriteria(distinctIds) }
    }

    override suspend fun deleteGradesForStudent(
        evaluationId: String,
        studentId: String,
    ): Option<Unit> =
        catchingWrite {
            rubricQueries.deleteGradesForStudent(
                evaluation_id = evaluationId,
                student_id = studentId,
            )
        }

    override suspend fun deleteGradesForEvaluation(evaluationId: String): Option<Unit> =
        catchingWrite { rubricQueries.deleteGradesForEvaluation(evaluationId) }

    // Explicit receiver below: Query declares its own `mapper` property, which would shadow ours.
    private fun Query<DbCriterionGrade>.observeGrades(): Flow<ImmutableList<CriterionGrade>> =
        asFlow()
            .mapToList(dispatcherProvider.io)
            .map { rows -> rows.map(this@CriterionGradeDaoImpl.mapper::toCriterionGrade).toImmutableList() }
            .flowOn(dispatcherProvider.io)
            .distinctUntilChanged()

    /** Deletes are idempotent: affected-row counts are ignored, only storage failures yield `None`. */
    private suspend fun catchingWrite(write: suspend () -> Long): Option<Unit> =
        withContext(dispatcherProvider.io) {
            Option.catch {
                write()
                Unit
            }
        }

    private companion object {
        /** SQLite before 3.32 (old Android versions) allows at most 999 values in one statement. */
        const val MAX_IDS_PER_QUERY = 999
    }
}
