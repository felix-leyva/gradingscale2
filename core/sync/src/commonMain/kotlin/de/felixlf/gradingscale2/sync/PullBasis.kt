package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.sync.store.SyncTransaction
import de.felixlf.gradingscale2.entities.sync.transport.TransportError

/** What the requests of a pull were based on. A page is applied only while all of it is still true. */
internal data class PullBasis(
    val uid: String,
    val epoch: Long?,
    val cursor: Long,
) {
    /**
     * Ask first in the transaction that writes: a sign-out, a reset for a full download (whose cursor this page would move
     * forward again, so that everything before it is missing for ever) or a push can happen while an answer is on its way.
     */
    suspend fun problemIn(transaction: SyncTransaction): PullProblem? {
        val state = transaction.state.read()
        return when {
            state.uid != uid -> PullProblem.Server(TransportError.OtherAccount)
            state.epoch != epoch || state.cursor != cursor -> PullProblem.StateChanged
            transaction.outbox.batch() != null -> PullProblem.BatchInFlight
            else -> null
        }
    }
}
