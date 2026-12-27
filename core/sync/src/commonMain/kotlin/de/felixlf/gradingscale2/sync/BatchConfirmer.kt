package de.felixlf.gradingscale2.sync

import arrow.core.Either
import arrow.core.getOrElse
import arrow.core.left
import de.felixlf.gradingscale2.entities.sync.FrozenBody
import de.felixlf.gradingscale2.entities.sync.SyncBase
import de.felixlf.gradingscale2.entities.sync.SyncBatchEncoder
import de.felixlf.gradingscale2.entities.sync.SyncRowEncoder
import de.felixlf.gradingscale2.entities.sync.store.FrozenRow
import de.felixlf.gradingscale2.entities.sync.store.KnownRow
import de.felixlf.gradingscale2.entities.sync.transport.FrozenBatch

/** Only after the ack named the batch. Writes the `sync_*` tables alone, so that no screen reloads (§4.2). */
internal class BatchConfirmer(private val store: OwnStore) {
    suspend fun confirm(batch: FrozenBatch): Either<PushResult, Unit> {
        val body = SyncBatchEncoder.read(batch.body).getOrElse { return PushResult.TryLater.left() }
        return store.transaction {
            outbox.rows(batch.id).forEach { knownRows.put(asKnown(it, body)) }
            if (body.createsEpoch) state.setEpoch(BatchFreezer.FIRST_EPOCH)
            outbox.clear(batch.id)
        }
    }

    /** From what was sent, not from the local row, which may have changed since. */
    private fun asKnown(row: FrozenRow, body: FrozenBody): KnownRow {
        val content = SyncRowEncoder.encodeKey(row.key).getOrNull()?.let(body::contentOf)
        return KnownRow(
            key = row.key,
            rev = row.rev,
            isDeleted = row.hash == null,
            hash = row.hash,
            base = content?.let { SyncBase.of(row.key.collection, it) },
        )
    }
}
