package de.felixlf.gradingscale2.entities.sync.store

import app.cash.sqldelight.async.coroutines.awaitAsList
import app.cash.sqldelight.async.coroutines.awaitAsOne
import app.cash.sqldelight.async.coroutines.awaitAsOneOrNull
import de.felixlf.gradingscale2.SyncStoreQueries
import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.SyncableStatus
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

internal class SqlLocalChanges(private val queries: SyncStoreQueries) : LocalChanges {
    override suspend fun mark(key: RowKey) {
        val capture = queries.selectState().awaitAsOneOrNull()?.capture ?: 0L
        failTransactionUnless(capture != 0L) { "Capture is off, so the mark would be lost" }
        val stored = StoredRowKey.of(key)
        queries.markChanged(stored.collection, stored.k1, stored.k2, stored.k3)
    }

    override suspend fun pending(): ImmutableList<RowKey> =
        queries.selectPendingKeys(::StoredRowKey).awaitAsList().map { it.toRowKey() }.toImmutableList()

    override suspend fun unsent(key: RowKey): SyncableStatus? {
        val stored = StoredRowKey.of(key)
        return queries.selectUnsentStatus(stored.collection, stored.k1, stored.k2, stored.k3).awaitAsOneOrNull()
            ?.let(SyncableStatus::valueOf)
    }

    override suspend fun drop(key: RowKey) {
        val stored = StoredRowKey.of(key)
        queries.deleteUnsent(stored.collection, stored.k1, stored.k2, stored.k3)
    }

    override suspend fun failed(error: String, collection: SyncCollectionType): ImmutableList<RowKey> =
        queries.selectFailedKeys(error = error, collection = collection.wireName, mapper = ::StoredRowKey).awaitAsList()
            .map { it.toRowKey() }
            .toImmutableList()

    override suspend fun hasFailed(): Boolean = queries.selectHasFailed().awaitAsOne()

    override suspend fun settle(key: RowKey, status: SyncableStatus, error: String?) {
        failTransactionUnless(status == SyncableStatus.FAILED || status == SyncableStatus.DISCARDED) { "$status does not end a change" }
        val stored = StoredRowKey.of(key)
        queries.settleUnsent(
            status = status.name,
            error = error,
            collection = stored.collection,
            k1 = stored.k1,
            k2 = stored.k2,
            k3 = stored.k3,
        )
    }
}
