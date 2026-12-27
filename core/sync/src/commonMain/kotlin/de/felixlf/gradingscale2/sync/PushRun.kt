package de.felixlf.gradingscale2.sync

import arrow.core.Either
import arrow.core.raise.either
import arrow.core.raise.ensure
import de.felixlf.gradingscale2.entities.sync.SyncableStatus
import de.felixlf.gradingscale2.entities.sync.transport.FrozenBatch
import de.felixlf.gradingscale2.entities.sync.transport.PushOutcome
import de.felixlf.gradingscale2.entities.sync.transport.ServerMeta
import de.felixlf.gradingscale2.entities.sync.transport.SyncAck
import de.felixlf.gradingscale2.entities.sync.transport.SyncTransport

/** One call of [PushChanges]: it asks for the gates of the server once. Left is why it stopped before it was done. */
internal class PushRun(
    private val transport: SyncTransport,
    private val store: OwnStore,
    private val unchangedRows: UnchangedRows,
    private val freezer: BatchFreezer,
    private val confirmer: BatchConfirmer,
) {
    private var mayWrite = false

    /**
     * Any batch found here is one whose way is unknown, whether an answer was lost or the app stopped, so nothing has to be
     * done at app start.
     */
    suspend fun resolve(): Either<PushResult, Unit> = either {
        val batch = store.transaction { outbox.batch()?.also { outbox.mark(it.id, SyncableStatus.UNKNOWN) } }.bind()
        if (batch != null) settle(batch).bind()
    }

    suspend fun push(): Either<PushResult, Unit> = either {
        resolve().bind()
        if (unchangedRows.drop().bind()) sendAll().bind()
    }

    private suspend fun settle(batch: FrozenBatch): Either<PushResult, Unit> = either {
        val ack = readMeta().bind().ack
        when {
            ack.names(batch) -> confirmer.confirm(batch).bind()
            ack.hasPassed(batch) -> store.transaction { outbox.release(batch.id) }.bind()
            else -> {
                requireMayWrite().bind()
                send(batch).bind()
            }
        }
    }

    private suspend fun sendAll(): Either<PushResult, Unit> = either {
        var server = readMeta().bind()
        requireMayWrite().bind()
        while (true) {
            val batch = freezer.freeze(server).bind() ?: break
            server = send(batch).bind()
        }
    }

    /** Right once the batch is confirmed, with the answer that proved it. */
    private suspend fun send(batch: FrozenBatch): Either<PushResult, ServerMeta> = either {
        when (val outcome = transport.push(batch)) {
            PushOutcome.Committed -> mark(batch, SyncableStatus.SENT).bind()
            // An earlier copy may have landed: the ack tells
            PushOutcome.Refused -> Unit
            PushOutcome.Unclear -> {
                mark(batch, SyncableStatus.UNKNOWN).bind()
                raise(PushResult.TryLater)
            }
            is PushOutcome.NotSent -> raise(outcome.error.toPushResult())
        }
        val server = readMeta().bind()
        ensure(server.ack.names(batch)) { PushResult.TryLater }
        confirmer.confirm(batch).bind()
        server
    }

    private suspend fun mark(batch: FrozenBatch, status: SyncableStatus): Either<PushResult, Unit> =
        store.transaction { outbox.mark(batch.id, status) }

    private suspend fun readMeta(): Either<PushResult, ServerMeta> = transport.meta().mapLeft { it.toPushResult() }

    private suspend fun requireMayWrite(): Either<PushResult, Unit> = either {
        if (mayWrite) return@either
        val pause = transport.config().mapLeft { it.toPushResult() }.bind().pauseOfWriting()
        if (pause != null) raise(PushResult.Paused(pause))
        mayWrite = true
    }

    private fun SyncAck?.names(batch: FrozenBatch): Boolean = this?.batch == batch.id

    /** The server takes only rising numbers, so a batch that is not named by now can never land. */
    private fun SyncAck?.hasPassed(batch: FrozenBatch): Boolean = this != null && seq >= batch.seq
}
