package de.felixlf.gradingscale2.entities.sync.store

import arrow.core.Option

/** The sync engine's view of the database. `None`: the transaction failed and nothing was written. */
interface SyncStore {
    /**
     * All of [block] or nothing. It may call only [SyncTransaction]: a network call or another dispatcher would leave the
     * thread that owns the transaction. Do not nest it: a nested SQLDelight transaction is no savepoint, its failure rolls
     * back the outer one too. Undoing only a part (one rubric, #111) needs a real `SAVEPOINT`.
     *
     * After a cancellation the result is unknown (the commit may have happened): read the state again.
     *
     * "Fails the transaction" in the interfaces below means: everything is rolled back and the result is `None`.
     */
    suspend fun <T> transaction(block: suspend SyncTransaction.() -> T): Option<T>
}
