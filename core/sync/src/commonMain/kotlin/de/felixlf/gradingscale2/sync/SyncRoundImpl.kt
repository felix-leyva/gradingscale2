package de.felixlf.gradingscale2.sync

import arrow.core.Either
import arrow.core.left
import arrow.core.raise.either
import arrow.core.raise.ensure
import de.felixlf.gradingscale2.entities.sync.SyncPause
import de.felixlf.gradingscale2.entities.sync.transport.ServerMeta
import de.felixlf.gradingscale2.entities.sync.transport.SyncTransport
import de.felixlf.gradingscale2.entities.sync.transport.TransportError

internal class SyncRoundImpl(
    private val transport: SyncTransport,
    private val unchangedRows: UnchangedRows,
    private val push: PushChanges,
    private val pull: PullAfterRefusal,
    private val devices: DeviceEntryKeeper,
    private val newReader: () -> ServerReader,
) : SyncRound {
    override suspend fun run(): RoundResult = fetch().fold(ifLeft = { resultOf(it) }, ifRight = { sendAfter(it) })

    /**
     * The devices come last, so that no change of this round waits for them, and only after a round in which all went well. A
     * change made while the entry is in flight waits for that one request (15 s limit).
     */
    private suspend fun sendAfter(meta: ServerMeta): RoundResult {
        val end = push.push()
        if (end == PushResult.Done) devices.keep(meta.devices)
        return resultOf(end)
    }

    /** The push drops unchanged rows itself, before its first request. */
    override suspend fun sendOnly(): RoundResult = resultOf(push.push())

    private suspend fun fetch(): Either<PushResult, ServerMeta> = either {
        // First, so that the number of waiting changes is right offline too (§4)
        unchangedRows.drop().bind()
        val settled = push.resolve()
        ensure(settled == PushResult.Done) { settled }
        val server = newReader()
        val meta = server.metaUnlessPaused().bind()
        pull.pull().mapLeft { server.unlessDeleted(it) }.bind()
        meta
    }

    /** `meta` goes first: its reader renews a refused token and finds out why nothing can be read. */
    private suspend fun ServerReader.metaUnlessPaused(): Either<PushResult, ServerMeta> = either {
        val meta = meta().bind()
        config().bind().pauseOfSync()?.let { raise(PushResult.Paused(it)) }
        meta
    }

    private suspend fun resultOf(end: PushResult): RoundResult = when (end) {
        PushResult.Done -> RoundResult.Done
        PushResult.TryLater -> if (isUnreachable()) RoundResult.Unreachable else RoundResult.TryLater
        PushResult.FullResyncNeeded -> RoundResult.FullResyncNeeded
        PushResult.StateMismatch -> RoundResult.Paused(SyncPause.OTHER_ACCOUNT)
        is PushResult.Paused -> RoundResult.Paused(end.reason)
    }

    /** [PushResult.TryLater] does not say, and "offline" would be untrue while the server refuses rows. */
    private suspend fun isUnreachable(): Boolean = transport.config() == TransportError.Unreachable.left()
}
