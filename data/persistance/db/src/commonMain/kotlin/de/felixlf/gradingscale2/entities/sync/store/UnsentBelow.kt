package de.felixlf.gradingscale2.entities.sync.store

import app.cash.sqldelight.async.coroutines.awaitAsList
import de.felixlf.gradingscale2.SyncApplyQueries
import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

/** Names the same rows as [RowDeletes] deletes below a key: a change there belongs here too. */
internal class UnsentBelow(private val queries: SyncApplyQueries) {
    suspend fun of(key: RowKey): ImmutableList<RowKey> = stored(key).map { it.toRowKey() }.toImmutableList()

    private suspend fun stored(key: RowKey): List<StoredRowKey> {
        val ids = key.components
        return when (key.collection) {
            SyncCollectionType.GradeScales -> queries.selectUnsentBelowGradeScale(ids[0], ::StoredRowKey).awaitAsList()
            SyncCollectionType.Rubrics -> queries.selectUnsentBelowRubric(ids[0], ::StoredRowKey).awaitAsList()
            SyncCollectionType.Classes -> queries.selectUnsentBelowClass(ids[0], ::StoredRowKey).awaitAsList()
            SyncCollectionType.Students -> queries.selectUnsentBelowStudent(ids[0], ::StoredRowKey).awaitAsList()
            SyncCollectionType.Evaluations -> queries.selectUnsentBelowEvaluation(ids[0], ::StoredRowKey).awaitAsList()
            SyncCollectionType.RosterRows -> queries.selectUnsentBelowRosterRow(ids[0], ids[1], ::StoredRowKey).awaitAsList()
            SyncCollectionType.Grades,
            SyncCollectionType.ClassMembers,
            SyncCollectionType.CriterionGrades,
            -> emptyList()
        }
    }
}
