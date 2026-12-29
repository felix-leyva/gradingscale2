package de.felixlf.gradingscale2.sync

import arrow.core.Either
import arrow.core.flatten
import arrow.core.left
import arrow.core.raise.either
import arrow.core.raise.ensure
import arrow.core.right
import de.felixlf.gradingscale2.entities.sync.SyncPause

/** Begins the complete download after a restore of the account (#117). The pull does it, and [ResyncEnd] ends it. */
internal class ResyncStart(private val store: OwnStore) {
    /**
     * [epoch] as the server has it now. Call it without a batch in flight and before the pull. Right: a pull may go on. Left:
     * nothing was changed here.
     */
    suspend fun beginIfRestored(server: ServerReader, epoch: Long?): Either<PushResult, Unit> = either {
        when (val decision = store.transaction { state -> AccountStateRule.decide(state, epoch) }.bind()) {
            AccountStateDecision.GoOn -> Unit
            AccountStateDecision.Stop -> raise(server.unlessDeleted(PushResult.FullResyncNeeded))
            is AccountStateDecision.DownloadAgain -> {
                ensure(!server.isAccountDeleting().bind()) { PushResult.Paused(SyncPause.ACCOUNT_DELETED) }
                begin(decision).bind()
            }
        }
    }

    /** Another worker on this database may have sent, begun or even ended something since the decision. */
    private suspend fun begin(decision: AccountStateDecision.DownloadAgain): Either<PushResult, Unit> = store.transaction { state ->
        when {
            outbox.batch() != null -> PushResult.TryLater.left()
            AccountStateRule.decide(state, decision.epoch) != decision -> Unit.right()
            else -> {
                // What an unsent change is based on stays. A dropped row would make an unsent deletion no change at all.
                knownRows.forgetRevisions()
                parkedRows.removeAll()
                this.state.beginOtherEpoch(decision.epoch).right()
            }
        }
    }.flatten()
}
