package de.felixlf.gradingscale2.sync

import arrow.core.Either
import arrow.core.raise.either
import de.felixlf.gradingscale2.entities.sync.SyncBatchEncoder
import de.felixlf.gradingscale2.entities.sync.SyncableStatus
import de.felixlf.gradingscale2.entities.sync.transport.FrozenBatch
import de.felixlf.gradingscale2.entities.sync.transport.ServerMeta

/** One call of [PushChanges]. Left is why it stopped before it was done. */
internal class PushRun(
    private val server: ServerReader,
    private val store: OwnStore,
    private val unchangedRows: UnchangedRows,
    private val confirmer: BatchConfirmer,
    private val sender: BatchSender,
    private val batchGiveUp: BatchGiveUp,
    private val pull: PullAfterRefusal,
    private val sendLoop: SendLoop,
) {
    /** Ends as a full resync only by [RefusalCheck], which has asked for a deletion. */
    suspend fun resolve(): Either<PushResult, Unit> = settleOpenBatch().map { }

    suspend fun push(): Either<PushResult, Unit> = settleAndSend().mapLeft { server.unlessDeleted(it) }

    private suspend fun settleAndSend(): Either<PushResult, Unit> = either {
        val givenUp = settleOpenBatch().bind()
        givenUp?.reason?.let { raise(it) }
        if (givenUp != null) pull.pull().bind()
        if (unchangedRows.drop().bind()) sendLoop.run(isAfterRefusal = givenUp != null).bind()
    }

    /**
     * Any batch found here is one whose way is unknown, whether an answer was lost or the app stopped, so nothing has to be
     * done at app start. Null: there was none, or its end says nothing about its rows.
     */
    private suspend fun settleOpenBatch(): Either<PushResult, BatchEnd.GivenUp?> = either {
        val batch = store.transaction { outbox.batch()?.also { outbox.mark(it.id, SyncableStatus.UNKNOWN) } }.bind()
        if (batch == null) null else settle(batch).bind()
    }

    private suspend fun settle(batch: FrozenBatch): Either<PushResult, BatchEnd.GivenUp?> = either {
        val meta = server.meta().bind()
        when (AckVerdict.of(meta.ack, batch)) {
            AckVerdict.ARRIVED -> {
                confirmer.confirm(batch).bind()
                null
            }
            AckVerdict.SPENT -> {
                store.transaction { outbox.release(batch.id) }.bind()
                null
            }
            // Released here, the rows would be sent again over newer ones
            AckVerdict.OLD_COPY -> raise(meta.oldCopy())
            AckVerdict.OPEN -> stillOpen(batch, meta).bind()
        }
    }

    private suspend fun stillOpen(batch: FrozenBatch, meta: ServerMeta): Either<PushResult, BatchEnd.GivenUp?> = either {
        if (isUnreadable(batch)) {
            batchGiveUp.giveUp(batch, meta, reason = null).bind()
            null
        } else {
            resend(batch, meta).bind() as? BatchEnd.GivenUp
        }
    }

    /** Without a chance to be taken it is given up at once, because no pull can run beside an open batch. */
    private suspend fun resend(batch: FrozenBatch, meta: ServerMeta): Either<PushResult, BatchEnd> = either {
        val pause = server.pauseOfWriting().bind()
        val reason = if (pause != null) PushResult.Paused(pause) else store.reasonOfEpoch(meta).bind()
        val end = if (reason == null) sender.send(batch, meta, asksWhy = true) else batchGiveUp.giveUp(batch, meta, reason)
        end.bind()
    }

    /** The stored text is damaged. The server would refuse it, or worse, understand something else. */
    private fun isUnreadable(batch: FrozenBatch): Boolean = SyncBatchEncoder.read(batch.body).isNone()
}
