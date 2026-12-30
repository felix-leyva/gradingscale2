package de.felixlf.gradingscale2.sync

import arrow.core.Either
import arrow.core.raise.either
import de.felixlf.gradingscale2.entities.sync.SyncBatchEncoder
import de.felixlf.gradingscale2.entities.sync.transport.FrozenBatch
import de.felixlf.gradingscale2.entities.sync.transport.ServerMeta
import de.felixlf.gradingscale2.entities.sync.transport.SyncTransport

/**
 * Takes a batch back. Its own number is spent first, because a late copy could still land after its rows were sent again
 * (§4.2); a refused batch may have one too, since an HTTP engine can repeat a request.
 */
internal class BatchGiveUp(
    private val deviceId: String,
    private val transport: SyncTransport,
    private val server: ServerReader,
    private val store: OwnStore,
    private val confirmer: BatchConfirmer,
    private val refusalCheck: RefusalCheck,
) {
    /** [meta] as it was just read: the burn has to name its epoch. Left: the batch could still land and stays. */
    suspend fun giveUp(batch: FrozenBatch, meta: ServerMeta, reason: PushResult?): Either<PushResult, BatchEnd> = either {
        // Whatever the answer is, the ack tells whether the number is spent
        transport.push(SyncBatchEncoder.burn(deviceId, batch, meta.epoch))
        val after = server.meta().bind()
        when (AckVerdict.of(after.ack, batch)) {
            AckVerdict.ARRIVED -> arrived(batch, after).bind()
            AckVerdict.SPENT -> {
                store.transaction { outbox.release(batch.id) }.bind()
                BatchEnd.GivenUp(after, reason)
            }
            AckVerdict.OPEN -> stillOpen(batch).bind()
            AckVerdict.OLD_COPY -> raise(after.oldCopy())
        }
    }

    private suspend fun stillOpen(batch: FrozenBatch): Either<PushResult, BatchEnd> = either {
        when (val finding = refusalCheck.check(batch).bind()) {
            is RefusalFinding.Arrived -> arrived(batch, finding.server).bind()
            is RefusalFinding.NotWanted -> raise(finding.reason ?: PushResult.TryLater)
            is RefusalFinding.TokenWasOld -> raise(PushResult.TryLater)
        }
    }

    private suspend fun arrived(batch: FrozenBatch, meta: ServerMeta): Either<PushResult, BatchEnd> =
        confirmer.confirm(batch).map { BatchEnd.Arrived(meta) }
}
