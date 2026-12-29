package de.felixlf.gradingscale2.sync

import arrow.core.Either
import arrow.core.flatten
import arrow.core.left
import arrow.core.raise.either
import arrow.core.raise.ensure
import arrow.core.right
import de.felixlf.gradingscale2.entities.sync.SyncPause
import de.felixlf.gradingscale2.entities.sync.store.SyncTransaction
import de.felixlf.gradingscale2.entities.sync.transport.ServerMeta

/**
 * Looks at the account before a pull (#117): begins the complete download after a restore, which the pull makes and [ResyncEnd]
 * ends, and ends one for which there is nothing to download.
 */
internal class ResyncStart(private val store: OwnStore) {
    /**
     * [meta] as the server has it now. Call it without a batch in flight. Right: a pull may go on. Left: nothing was changed
     * here.
     */
    suspend fun prepare(server: ServerReader, meta: ServerMeta): Either<PushResult, Unit> = either {
        when (val decision = store.transaction { state -> AccountStateRule.decide(state, meta) }.bind()) {
            AccountStateDecision.GoOn -> Unit
            AccountStateDecision.Stop -> raise(server.unlessDeleted(PushResult.FullResyncNeeded))
            is AccountStateDecision.OldCopy -> raise(PushResult.OldCopy(decision.ack))
            AccountStateDecision.NothingToDownload, is AccountStateDecision.DownloadAgain -> {
                ensure(!server.isAccountDeleting().bind()) { PushResult.Paused(SyncPause.ACCOUNT_DELETED) }
                carryOut(decision, meta).bind()
            }
        }
    }

    /** Another worker on this database may have sent, begun or even ended something since the decision. */
    private suspend fun carryOut(decision: AccountStateDecision, meta: ServerMeta): Either<PushResult, Unit> =
        store.transaction { state ->
            when {
                outbox.batch() != null -> PushResult.TryLater.left()
                AccountStateRule.decide(state, meta) != decision -> Unit.right()
                decision is AccountStateDecision.DownloadAgain -> begin(decision.epoch).right()
                else -> endWithoutDownload().right()
            }
        }.flatten()

    private suspend fun SyncTransaction.begin(epoch: Long) {
        downloadFromStart()
        state.beginOtherEpoch(epoch)
    }

    /** In one transaction, or a stop between the two would leave a download that nothing ends. The push makes the first epoch. */
    private suspend fun SyncTransaction.endWithoutDownload() {
        OldCopyEntries(this).settle()
        state.endResync()
    }
}
