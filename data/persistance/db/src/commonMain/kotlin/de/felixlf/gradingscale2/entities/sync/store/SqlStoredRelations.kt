package de.felixlf.gradingscale2.entities.sync.store

import app.cash.sqldelight.async.coroutines.awaitAsList
import app.cash.sqldelight.async.coroutines.awaitAsOne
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

    override suspend fun studentsMissingInClass(classId: String): ImmutableList<String> =
        queries.selectStudentsMissingInClass(classId).awaitAsList().toImmutableList()

    override suspend fun nextMemberPosition(classId: String): Int =
        queries.selectNextMemberPosition(classId).awaitAsOne().toInt()

    override suspend fun membersOf(classId: String): ImmutableList<RowKey> =
        queries.selectMembersOfClass(classId).awaitAsList()
            .map { RowKey(SyncCollectionType.ClassMembers, persistentListOf(it.class_id, it.student_id)) }
            .toImmutableList()

    override suspend fun nextRosterPosition(evaluationId: String): Int =
        queries.selectNextRosterPosition(evaluationId).awaitAsOne().toInt()

    override suspend fun childrenOnlyOnServer(): ImmutableList<RowKey> =
        queries.selectChildrenOnlyOnServer(::StoredRowKey).awaitAsList().map { it.toRowKey() }.toImmutableList()

    override suspend fun rootsOnlyOnServer(): ImmutableList<RowKey> =
        queries.selectRootsOnlyOnServer(::StoredRowKey).awaitAsList().map { it.toRowKey() }.toImmutableList()
}
