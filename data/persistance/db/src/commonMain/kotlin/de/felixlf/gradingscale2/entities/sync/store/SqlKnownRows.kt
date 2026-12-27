package de.felixlf.gradingscale2.entities.sync.store

import app.cash.sqldelight.async.coroutines.awaitAsOneOrNull
import de.felixlf.gradingscale2.SyncStoreQueries
import de.felixlf.gradingscale2.entities.sync.RowKey

internal class SqlKnownRows(private val queries: SyncStoreQueries) : KnownRows {
    override suspend fun find(key: RowKey): KnownRow? {
        val stored = StoredRowKey.of(key)
        return queries.selectKnownRow(stored.collection, stored.k1, stored.k2, stored.k3).awaitAsOneOrNull()
            ?.let { KnownRow(key, rev = it.rev, isDeleted = it.deleted != 0L, hash = it.hash, base = it.body) }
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
}
