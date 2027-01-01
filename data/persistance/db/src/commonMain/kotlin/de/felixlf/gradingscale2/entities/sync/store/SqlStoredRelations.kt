package de.felixlf.gradingscale2.entities.sync.store

import app.cash.sqldelight.async.coroutines.awaitAsList
import app.cash.sqldelight.async.coroutines.awaitAsOne
import app.cash.sqldelight.async.coroutines.awaitAsOneOrNull
import de.felixlf.gradingscale2.SyncReconcileQueries
import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

internal class SqlStoredRelations(private val queries: SyncReconcileQueries) : StoredRelations {
    override suspend fun rubricsWithoutLevelsOf(scaleId: String): ImmutableList<RowKey> =
        queries.selectRubricsWithoutLevelsOfScale(scaleId).awaitAsList()
            .map { RowKey(SyncCollectionType.Rubrics, persistentListOf(it)) }
            .toImmutableList()

    override suspend fun rubricsOf(scaleId: String): ImmutableList<RowKey> =
        queries.selectRubricsOfScale(scaleId).awaitAsList()
            .map { RowKey(SyncCollectionType.Rubrics, persistentListOf(it)) }
            .toImmutableList()

    override suspend fun onePerGradeRubricsOf(scaleId: String): ImmutableList<RowKey> =
        queries.selectOnePerGradeRubricsOfScale(scaleId).awaitAsList()
            .map { RowKey(SyncCollectionType.Rubrics, persistentListOf(it)) }
            .toImmutableList()

    override suspend fun studentsMissingInClass(classId: String): ImmutableList<String> =
        queries.selectStudentsMissingInClass(classId).awaitAsList().toImmutableList()

    override suspend fun nextMemberPosition(classId: String): Int =
        queries.selectNextMemberPosition(classId).awaitAsOne().toInt()

    override suspend fun membersOf(classId: String): ImmutableList<RowKey> =
        queries.selectMembersOfClass(classId).awaitAsList()
            .map { RowKey(SyncCollectionType.ClassMembers, persistentListOf(it.class_id, it.student_id)) }
            .toImmutableList()

    override suspend fun evaluationsOf(classId: String): ImmutableList<RowKey> =
        queries.selectEvaluationsOfClass(classId).awaitAsList()
            .map { RowKey(SyncCollectionType.Evaluations, persistentListOf(it)) }
            .toImmutableList()

    override suspend fun firstEvaluationWith(rubricId: String): RowKey? =
        queries.selectFirstEvaluationOfRubric(rubricId).awaitAsOneOrNull()
            ?.let { RowKey(SyncCollectionType.Evaluations, persistentListOf(it)) }

    override suspend fun rubricWith(criterionId: String): RowKey? =
        queries.selectRubricOfCriterion(criterionId).awaitAsOneOrNull()
            ?.let { RowKey(SyncCollectionType.Rubrics, persistentListOf(it)) }

    override suspend fun nextRosterPosition(evaluationId: String): Int =
        queries.selectNextRosterPosition(evaluationId).awaitAsOne().toInt()

    override suspend fun rosterDifferences(): ImmutableList<RosterDifference> =
        (membersNotOnRoster() + rosterRowsWithoutMember()).toImmutableList()

    private suspend fun membersNotOnRoster(): List<RosterDifference> = queries.selectMembersNotOnRoster().awaitAsList().map {
        RosterDifference(
            classId = it.class_id,
            evaluationId = it.evaluation_id,
            studentId = it.student_id,
            isMember = true,
            isOnRoster = it.left_class != null,
            hasLeft = it.left_class != null,
            isGraded = it.is_graded,
        )
    }

    private suspend fun rosterRowsWithoutMember(): List<RosterDifference> = queries.selectRosterRowsWithoutMember().awaitAsList().map {
        RosterDifference(
            classId = it.class_id,
            evaluationId = it.evaluation_id,
            studentId = it.student_id,
            isMember = false,
            isOnRoster = true,
            hasLeft = false,
            isGraded = it.is_graded,
        )
    }

    override suspend fun childrenOnlyOnServer(): ImmutableList<RowKey> =
        queries.selectChildrenOnlyOnServer(::StoredRowKey).awaitAsList().map { it.toRowKey() }.toImmutableList()

    override suspend fun rootsOnlyOnServer(): ImmutableList<RowKey> =
        queries.selectRootsOnlyOnServer(::StoredRowKey).awaitAsList().map { it.toRowKey() }.toImmutableList()
}
