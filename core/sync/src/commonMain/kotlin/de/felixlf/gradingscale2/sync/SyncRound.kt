package de.felixlf.gradingscale2.sync

/** One pass over the account. It never waits and never repeats: only the caller decides when to come back (#115). */
interface SyncRound {
    /** Settles a batch in flight, asks whether sync is allowed, takes over what others wrote and sends what changed here. */
    suspend fun run(): RoundResult

    /** For the way to the background: no pull first, because the time may be over any moment. */
    suspend fun sendOnly(): RoundResult
}
