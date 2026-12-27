package de.felixlf.gradingscale2.db

import de.felixlf.gradingscale2.entities.sync.ContentHash
import de.felixlf.gradingscale2.entities.sync.RowKeyCodec
import de.felixlf.gradingscale2.entities.sync.RowWrite
import de.felixlf.gradingscale2.entities.sync.SyncBase
import de.felixlf.gradingscale2.entities.sync.SyncBatchEncoder
import de.felixlf.gradingscale2.entities.sync.SyncRowEncoder
import de.felixlf.gradingscale2.entities.sync.store.KnownRow
import de.felixlf.gradingscale2.entities.sync.store.LocalRow
import de.felixlf.gradingscale2.entities.sync.transport.PushOutcome
import de.felixlf.gradingscale2.sync.RowChange
import kotlinx.collections.immutable.toImmutableList
import kotlin.test.assertEquals

/** Sends what is pending in one batch that arrives, until #110 brings the push. */
internal suspend fun SyncWorld.pushAll() {
    val meta = checkNotNull(transport.meta().getOrNull())
    val state = inStore { state.read() }
    val sent = inStore {
        changes.pending().associateWith { key ->
            val known = knownRows.find(key)
            val rev = (known?.rev ?: 0) + 1
            when (val change = RowChange.between(localRows.read(key), known)) {
                is RowChange.Upsert -> RowWrite.Upsert(checkNotNull(SyncRowEncoder.encode(change.item).getOrNull()), rev)
                RowChange.Delete -> RowWrite.Tombstone(checkNotNull(RowKeyCodec.encode(key).getOrNull()), key.collection, rev)
                else -> null
            }
        }
    }
    val rows = sent.values.filterNotNull()
    if (rows.isNotEmpty()) {
        val epoch = meta.epoch ?: 1
        val id = "b${state.nextSeq}"
        val batch = SyncBatchEncoder.batch(deviceId, id, state.nextSeq, epoch, createsEpoch = meta.epoch == null, rows.toImmutableList())
        assertEquals(PushOutcome.Committed, transport.push(batch))
        inStore {
            this.state.setNextSeq(state.nextSeq + 1)
            this.state.setEpoch(epoch)
        }
    }
    inStore {
        sent.forEach { (key, write) ->
            val item = (localRows.read(key) as? LocalRow.Present)?.item
            if (write != null) {
                val base = item?.let(SyncBase::of)
                knownRows.put(KnownRow(key, write.rev, isDeleted = item == null, hash = item?.let(ContentHash::of), base = base))
            }
            changes.drop(key)
        }
    }
}
