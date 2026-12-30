package de.felixlf.gradingscale2.entities.sync.store

import app.cash.sqldelight.async.coroutines.awaitAsList
import app.cash.sqldelight.async.coroutines.awaitAsOne
import app.cash.sqldelight.async.coroutines.awaitAsOneOrNull
import de.felixlf.gradingscale2.SyncStoreQueries
import de.felixlf.gradingscale2.entities.sync.ContentHash
import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.SyncBase
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.SyncItem
import de.felixlf.gradingscale2.entities.sync.SyncableStatus
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

internal class SqlLocalChanges(
    private val queries: SyncStoreQueries,
    private val localRows: LocalRows,
) : LocalChanges {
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

    override suspend fun setAsOldCopy() {
        queries.deleteOldCopyBesideFrozen()
        queries.deleteUnsentBesideSent()
        queries.setAsOldCopy()
        queries.deleteAnyBatch()
        ofOldCopy().forEach { keepContent(it.key) }
    }

    override suspend fun ofOldCopy(): ImmutableList<OldCopyEntry> = queries.selectOldCopies().awaitAsList().map {
        entryOf(StoredRowKey(it.collection, it.k1, it.k2, it.k3).toRowKey(), it.sent_rev, it.sent_hash, it.old_base)
    }.toImmutableList()

    override suspend fun oldCopy(key: RowKey): OldCopyEntry? {
        val stored = StoredRowKey.of(key)
        return queries.selectOldCopy(stored.collection, stored.k1, stored.k2, stored.k3).awaitAsOneOrNull()
            ?.let { entryOf(key, it.sent_rev, it.sent_hash, it.old_base) }
    }

    override suspend fun dropOldCopy(key: RowKey) {
        val stored = StoredRowKey.of(key)
        queries.deleteOldCopy(stored.collection, stored.k1, stored.k2, stored.k3)
    }

    override suspend fun settleOldCopy(key: RowKey) {
        if (unsent(key) != null) return dropOldCopy(key)
        val stored = StoredRowKey.of(key)
        queries.settleOldCopy(stored.collection, stored.k1, stored.k2, stored.k3)
    }

    /** A rubric is kept whole, because a merge needs it. Of all other rows the hash is enough to tell whether they were changed since. */
    private suspend fun keepContent(key: RowKey) {
        val item = (localRows.read(key) as? LocalRow.Present)?.item ?: return
        val content = if (item is SyncItem.Rubric) SyncBase.of(item) else ContentHash.of(item)
        val stored = StoredRowKey.of(key)
        queries.setOldBase(base = content, collection = stored.collection, k1 = stored.k1, k2 = stored.k2, k3 = stored.k3)
    }

    private fun entryOf(key: RowKey, sentRev: Long?, sentHash: String?, content: String?): OldCopyEntry {
        val base = content.takeIf { key.collection == SyncCollectionType.Rubrics }
        val hash = if (base == null) content else SyncBase.read(key, base).getOrNull()?.let { ContentHash.of(it) }
        return OldCopyEntry(key, sentRev, sentHash, hash, base)
    }
}
