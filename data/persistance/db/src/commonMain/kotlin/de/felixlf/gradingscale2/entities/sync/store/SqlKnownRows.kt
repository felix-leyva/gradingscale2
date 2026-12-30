package de.felixlf.gradingscale2.entities.sync.store

import app.cash.sqldelight.async.coroutines.awaitAsList
import app.cash.sqldelight.async.coroutines.awaitAsOneOrNull
import de.felixlf.gradingscale2.SyncStoreQueries
import de.felixlf.gradingscale2.Sync_row
import de.felixlf.gradingscale2.entities.sync.RowKey
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

internal class SqlKnownRows(private val queries: SyncStoreQueries) : KnownRows {
    override suspend fun find(key: RowKey): KnownRow? {
        val stored = StoredRowKey.of(key)
        return queries.selectKnownRow(stored.collection, stored.k1, stored.k2, stored.k3).awaitAsOneOrNull()?.asKnownRow()
    }

    override suspend fun put(row: KnownRow) {
        val stored = StoredRowKey.of(row.key)
        queries.putKnownRow(
            collection = stored.collection,
            k1 = stored.k1,
            k2 = stored.k2,
            k3 = stored.k3,
            rev = row.rev,
            deleted = if (row.isDeleted) 1L else 0L,
            hash = row.hash,
            body = row.base,
        )
    }

    override suspend fun forgetRevisions() {
        queries.forgetRevisions()
    }

    override suspend fun withoutRevision(): ImmutableList<KnownRow> =
        queries.selectKnownRowsWithoutRevision().awaitAsList().map { it.asKnownRow() }.toImmutableList()

    override suspend fun remove(key: RowKey) {
        val stored = StoredRowKey.of(key)
        queries.deleteKnownRow(stored.collection, stored.k1, stored.k2, stored.k3)
    }

    private fun Sync_row.asKnownRow() = KnownRow(
        key = StoredRowKey(collection, k1, k2, k3).toRowKey(),
        rev = rev,
        isDeleted = deleted != 0L,
        hash = hash,
        base = body,
    )
}
