package de.felixlf.gradingscale2.sync

import arrow.core.Either
import arrow.core.raise.either
import de.felixlf.gradingscale2.entities.sync.SyncPause
import de.felixlf.gradingscale2.entities.sync.transport.FrozenBatch
import de.felixlf.gradingscale2.entities.sync.transport.ServerMeta

/** The server does not say why it refuses a batch, so everything that is not the batch is ruled out first (§4.3). */
internal class RefusalCheck(
    private val server: ServerReader,
    private val store: OwnStore,
) {
    /** Left: the server takes nothing from this account now, not even the burn that would give the batch up. */
    suspend fun check(batch: FrozenBatch): Either<PushResult, RefusalFinding> = either {
        val hadRefreshedToken = server.hasRefreshedToken
        val meta = server.meta().bind()
        when {
            meta.names(batch) -> RefusalFinding.Arrived(meta)
            server.hasRefreshedToken != hadRefreshedToken -> RefusalFinding.TokenWasOld(meta)
            server.isAccountDeleting().bind() -> raise(PushResult.Paused(SyncPause.ACCOUNT_DELETED))
            else -> RefusalFinding.NotWanted(meta, reasonOutsideTheBatch(meta).bind())
        }
    }

    private suspend fun reasonOutsideTheBatch(meta: ServerMeta): Either<PushResult, PushResult?> = either {
        val pause = server.config().bind().pauseOfSync()
        if (pause != null) PushResult.Paused(pause) else store.reasonOfEpoch(meta).bind()
    }
}
