package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.sync.transport.TransportError

/** Why a pull stopped. What it had applied before stays. */
sealed interface PullProblem {
    /**
     * With [TransportError.OtherAccount] the caller compares `sync_state` with its own account again: the data may be
     * another one's by now, not only the sign-in.
     */
    data class Server(val error: TransportError) : PullProblem

    /** Never apply over a frozen batch: only its answer tells which local changes arrived. */
    data object BatchInFlight : PullProblem

    /**
     * The server's epoch is not the local one, or the account lost its rows during a complete download, which now begins again
     * (#117). The page is not applied, and the next look at the account decides.
     */
    data object EpochChanged : PullProblem

    /** Account or cursor changed since the page was asked for, so the answer no longer fits. Ask again. */
    data object StateChanged : PullProblem

    /** The database refused the round. */
    data object NotStored : PullProblem
}
