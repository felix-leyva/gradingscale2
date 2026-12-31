package de.felixlf.gradingscale2.entities.sync.store

import app.cash.sqldelight.async.coroutines.awaitAsList
import app.cash.sqldelight.async.coroutines.awaitAsOne
import de.felixlf.gradingscale2.ClassesQueries
import de.felixlf.gradingscale2.Criterion_grade
import de.felixlf.gradingscale2.RubricQueries
import de.felixlf.gradingscale2.SyncReconcileQueries
import de.felixlf.gradingscale2.entities.daos.rubric.RubricSqlReferenceValidator
import de.felixlf.gradingscale2.entities.models.rubric.CriterionGrade
import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.SyncItem
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

internal class SqlLocalRowWriter(
    private val upserts: RowUpserts,
    private val deletes: RowDeletes,
    private val unsent: UnsentBelow,
    private val referenceValidator: RubricSqlReferenceValidator,
    private val rubricQueries: RubricQueries,
    private val classesQueries: ClassesQueries,
    private val reconcileQueries: SyncReconcileQueries,
) : LocalRowWriter {
    override suspend fun write(item: SyncItem): Boolean {
        if (item is SyncItem.CriterionGrade && !hasTarget(item)) return false
        upserts.upsert(item)
        return true
    }

    override suspend fun gradesLostBy(rubric: SyncItem.Rubric): ImmutableList<SyncItem.CriterionGrade> {
        val storedCriteria = rubricQueries.selectCriteriaByRubricId(rubric.rubric.id).awaitAsList().map { it.id }
        val lostCriteria = storedCriteria.filterNot { it in rubric.rubric.leafCriterionIds }
        if (lostCriteria.isEmpty()) return persistentListOf()
        return rubricQueries.selectGradesForCriteria(lostCriteria).awaitAsList().toItems()
    }

    override suspend fun gradesLostBy(evaluation: SyncItem.Evaluation): ImmutableList<SyncItem.CriterionGrade> =
        rubricQueries.selectGradesOnOtherRubrics(evaluation.id, evaluation.rubricId).awaitAsList().toItems()

    override suspend fun delete(key: RowKey) = deletes.delete(key)

    override suspend fun unsentBelow(key: RowKey): ImmutableList<RowKey> = unsent.of(key)

    override suspend fun isInUse(key: RowKey): Boolean = when (key.collection) {
        SyncCollectionType.Classes -> classesQueries.countEvaluationsForClass(key.components.first()).awaitAsOne() > 0L
        SyncCollectionType.Rubrics -> rubricQueries.countEvaluationsForRubric(key.components.first()).awaitAsOne() > 0L
        SyncCollectionType.RosterRows ->
            reconcileQueries.countGradesOnRosterRow(evaluation_id = key.components[0], student_id = key.components[1]).awaitAsOne() > 0L
        else -> false
    }

    private fun List<Criterion_grade>.toItems(): ImmutableList<SyncItem.CriterionGrade> =
        map { SyncItem.CriterionGrade(it.evaluation_id, it.student_id, it.criterion_id, it.level_key, it.exact_percent) }
            .toImmutableList()

    private suspend fun hasTarget(grade: SyncItem.CriterionGrade): Boolean = referenceValidator.isValidGradeTarget(
        CriterionGrade(grade.evaluationId, grade.studentId, grade.criterionId, grade.levelKey, grade.exactPercent),
    )
}
