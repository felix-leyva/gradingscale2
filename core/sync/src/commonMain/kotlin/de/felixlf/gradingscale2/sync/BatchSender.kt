package de.felixlf.gradingscale2.sync

import arrow.core.Either
import arrow.core.raise.either
import de.felixlf.gradingscale2.entities.sync.SyncableStatus
import de.felixlf.gradingscale2.entities.sync.transport.FrozenBatch
import de.felixlf.gradingscale2.entities.sync.transport.PushOutcome
import de.felixlf.gradingscale2.entities.sync.transport.ServerMeta
import de.felixlf.gradingscale2.entities.sync.transport.SyncTransport

/** Sends the batch of the outbox and follows it to its end. */
internal class BatchSender(
    private val transport: SyncTransport,
    private val server: ServerReader,
    private val store: OwnStore,
    private val confirmer: BatchConfirmer,
    private val refusalCheck: RefusalCheck,
    private val batchGiveUp: BatchGiveUp,
) {
    /**
     * [meta] is the last answer before this batch. [asksWhy]: a refusal is explained before the batch is given up; not
     * needed again for each step of a split. Left: the batch is still open.
     */
    suspend fun send(batch: FrozenBatch, meta: ServerMeta, asksWhy: Boolean): Either<PushResult, BatchEnd> = either {
        when (val outcome = transport.push(batch)) {
            PushOutcome.Committed -> confirmed(batch).bind()
            PushOutcome.Refused -> if (asksWhy) refused(batch).bind() else batchGiveUp.giveUp(batch, meta, reason = null).bind()
            PushOutcome.Unclear -> {
                mark(batch, SyncableStatus.UNKNOWN).bind()
                raise(PushResult.TryLater)
            }
            is PushOutcome.NotSent -> raise(outcome.error.toPushResult())
        }
    }

    private suspend fun confirmed(batch: FrozenBatch): Either<PushResult, BatchEnd> = either {
        mark(batch, SyncableStatus.SENT).bind()
        val meta = server.meta().bind()
        when (AckVerdict.of(meta.ack, batch)) {
            AckVerdict.ARRIVED -> confirmer.confirm(batch).bind()
            AckVerdict.OPEN, AckVerdict.SPENT -> raise(PushResult.TryLater)
            AckVerdict.OLD_COPY -> raise(meta.oldCopy())
        }
        BatchEnd.Arrived(meta)
    }

    private suspend fun refused(batch: FrozenBatch): Either<PushResult, BatchEnd> = either {
        when (val finding = refusalCheck.check(batch).bind()) {
            is RefusalFinding.Arrived -> {
                confirmer.confirm(batch).bind()
                BatchEnd.Arrived(finding.server)
            }
            // The refusal said nothing about the batch. There is one new token per call, so this happens once
            is RefusalFinding.TokenWasOld -> send(batch, finding.server, asksWhy = true).bind()
            is RefusalFinding.NotWanted -> batchGiveUp.giveUp(batch, finding.server, finding.reason).bind()
        }
    }

    private suspend fun mark(batch: FrozenBatch, status: SyncableStatus): Either<PushResult, Unit> =
        store.transaction { outbox.mark(batch.id, status) }
}
