package de.felixlf.gradingscale2.entities.sync.store

import app.cash.sqldelight.async.coroutines.awaitAsList
import de.felixlf.gradingscale2.SyncNoticeQueries
import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.SyncBase
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

/** Reads the changes that the server refuses. Nothing about them is stored but their entry, so the names are never stale. */
internal class RefusedChangeReader(
    private val queries: SyncNoticeQueries,
    private val localRows: LocalRows,
    private val knownRows: KnownRows,
) {
    private val names = RowNames(localRows)

    /** The newest first. */
    suspend fun read(): ImmutableList<RefusedChange> = queries.selectRefused().awaitAsList().map { entry ->
        val key = StoredRowKey(entry.collection, entry.k1, entry.k2, entry.k3).toRowKey()
        val row = localRows.read(key)
        RefusedChange(
            key = key,
            name = names.nameOf(key) ?: if (row is LocalRow.Gone) lastKnownName(key) else null,
            evaluationName = names.evaluationNameOf(key),
            isDeletion = row is LocalRow.Gone,
            code = entry.last_error.orEmpty(),
        )
    }.toImmutableList()

    /** Of something that was deleted here only rubrics and classes keep their content. */
    private suspend fun lastKnownName(key: RowKey): String? =
        knownRows.find(key)?.base?.let { SyncBase.read(key, it).getOrNull() }?.let(names::ownNameOf)
}
