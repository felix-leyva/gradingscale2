package de.felixlf.gradingscale2.entities.sync.store

import app.cash.sqldelight.async.coroutines.awaitAsList
import de.felixlf.gradingscale2.SyncNoticeQueries
import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.SyncBase
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.SyncItem
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/** Reads the changes that the server refuses. Nothing about them is stored but their entry, so the names are never stale. */
internal class RefusedChangeReader(
    private val queries: SyncNoticeQueries,
    private val localRows: LocalRows,
    private val knownRows: KnownRows,
) {
    /** The newest first. */
    suspend fun read(): ImmutableList<RefusedChange> = queries.selectRefused().awaitAsList().map { entry ->
        val key = StoredRowKey(entry.collection, entry.k1, entry.k2, entry.k3).toRowKey()
        val row = localRows.read(key)
        RefusedChange(
            key = key,
            name = nameOf(key, row),
            evaluationName = evaluationNameOf(key),
            isDeletion = row is LocalRow.Gone,
            code = entry.last_error.orEmpty(),
        )
    }.toImmutableList()

    private suspend fun nameOf(key: RowKey, row: LocalRow): String? = when (key.collection) {
        SyncCollectionType.Grades -> (itemOf(row) as? SyncItem.Grade)?.let { storedName(SyncCollectionType.GradeScales, it.scaleId) }
        SyncCollectionType.ClassMembers,
        SyncCollectionType.RosterRows,
        SyncCollectionType.CriterionGrades,
        -> storedName(SyncCollectionType.Students, key.components[1])
        SyncCollectionType.GradeScales,
        SyncCollectionType.Rubrics,
        SyncCollectionType.Classes,
        SyncCollectionType.Students,
        SyncCollectionType.Evaluations,
        -> ownName(if (row is LocalRow.Gone) lastKnown(key) else itemOf(row))
    }

    private suspend fun evaluationNameOf(key: RowKey): String? = when (key.collection) {
        SyncCollectionType.RosterRows,
        SyncCollectionType.CriterionGrades,
        -> storedName(SyncCollectionType.Evaluations, key.components[0])
        else -> null
    }

    private suspend fun storedName(collection: SyncCollectionType, id: String): String? =
        ownName(itemOf(localRows.read(RowKey(collection, persistentListOf(id)))))

    private fun itemOf(row: LocalRow): SyncItem? = (row as? LocalRow.Present)?.item

    /** Of something that was deleted here. Only rubrics and classes keep their content. */
    private suspend fun lastKnown(key: RowKey): SyncItem? =
        knownRows.find(key)?.base?.let { SyncBase.read(key, it).getOrNull() }

    private fun ownName(item: SyncItem?): String? = when (item) {
        is SyncItem.GradeScale -> item.name
        is SyncItem.Rubric -> item.rubric.name
        is SyncItem.SchoolClass -> item.name
        is SyncItem.Student -> item.name
        is SyncItem.Evaluation -> item.name
        is SyncItem.Grade, is SyncItem.ClassMember, is SyncItem.RosterRow, is SyncItem.CriterionGrade, null -> null
    }
}
