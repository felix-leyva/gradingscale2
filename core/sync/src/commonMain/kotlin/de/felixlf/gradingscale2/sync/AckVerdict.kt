package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.sync.SyncBatchEncoder
import de.felixlf.gradingscale2.entities.sync.transport.FrozenBatch
import de.felixlf.gradingscale2.entities.sync.transport.SyncAck

/**
 * What the ack of this device says (§4.2, #117). The one place that reads it. A number is raised in the database before its batch
 * is sent, so an ack ahead of the database was earned by another copy of it, and two copies can use the same number.
 *
 * Only a hint until [isStillOldCopy] says it in the transaction that acts on it: another worker on this database can have gone on
 * between the read of the batch and that of the ack.
 */
internal enum class AckVerdict {
    /** The batch can still land. */
    OPEN,

    /** Nothing else proves that the batch arrived. */
    ARRIVED,

    /** The burn of the batch took its number, so it can never land. */
    SPENT,

    /** Another copy of this database sends under the same device id. */
    OLD_COPY,
    ;

    companion object {
        fun of(ack: SyncAck?, batch: FrozenBatch): AckVerdict = when {
            ack == null || ack.seq < batch.seq -> OPEN
            ack.seq > batch.seq -> OLD_COPY
            ack.batch == batch.id -> ARRIVED
            ack.batch == SyncBatchEncoder.burnIdOf(batch) -> SPENT
            else -> OLD_COPY
        }

        /** Without a batch in flight. */
        fun isOldCopy(ack: SyncAck?, nextSeq: Long): Boolean = ack != null && ack.seq >= nextSeq

        /** [batch] and [nextSeq] as they are stored now, [ack] as it was read before. */
        fun isStillOldCopy(ack: SyncAck, batch: FrozenBatch?, nextSeq: Long): Boolean =
            if (batch == null) isOldCopy(ack, nextSeq) else of(ack, batch) == OLD_COPY
    }
}
