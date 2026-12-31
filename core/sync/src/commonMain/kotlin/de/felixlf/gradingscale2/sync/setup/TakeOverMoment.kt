package de.felixlf.gradingscale2.sync.setup

import de.felixlf.gradingscale2.entities.models.account.Account
import de.felixlf.gradingscale2.entities.sync.store.SyncState

/** Everything a take-over is decided from, read in its own transaction. */
internal class TakeOverMoment(
    val owner: SyncState,
    /** Rows that would be lost with this database, set-aside grades too. */
    val unsentChanges: Int,
    val local: LocalContent,
    val snapshot: AccountSnapshot,
    val shipped: ShippedContent,
    /** The signed-in account, the one of [snapshot]. */
    val account: Account,
)
