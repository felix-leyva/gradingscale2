package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.sync.store.Resync
import de.felixlf.gradingscale2.entities.sync.store.SyncState
import de.felixlf.gradingscale2.entities.sync.store.SyncTransaction
import de.felixlf.gradingscale2.entities.sync.transport.TransportError

/** What the requests of a pull were based on. A page is applied only while all of it is still true. */
internal data class PullBasis(
    val uid: String,
    val deviceId: String?,
    val epoch: Long?,
    val cursor: Long,
    val resync: Resync?,
) {
    /**
     * Ask first in the transaction that writes: a sign-out, a reset for a full download (whose cursor this page would move
     * forward again, so that everything before it is missing for ever) or a push can happen while an answer is on its way. A
     * reset during another full download changes neither epoch nor cursor, only [resync] or [deviceId].
     */
    suspend fun problemIn(transaction: SyncTransaction): PullProblem? {
        val state = transaction.state.read()
        return when {
            state.uid != uid -> PullProblem.Server(TransportError.OtherAccount)
            of(uid, state) != this -> PullProblem.StateChanged
            transaction.outbox.batch() != null -> PullProblem.BatchInFlight
            else -> null
        }
    }

    companion object {
        fun of(uid: String, state: SyncState) = PullBasis(uid, state.deviceId, state.epoch, state.cursor, state.resync)
    }
}
