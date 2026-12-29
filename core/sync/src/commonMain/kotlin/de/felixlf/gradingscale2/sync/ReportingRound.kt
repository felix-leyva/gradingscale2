package de.felixlf.gradingscale2.sync

/**
 * Tells of every round that ended well, which the progress of the worker cannot: a result equal to the one before changes
 * nothing there. The last send to the background does not count, because it does not pull.
 */
internal class ReportingRound(private val round: SyncRound, private val onDone: () -> Unit) : SyncRound {
    override suspend fun run(): RoundResult = round.run().also { if (it == RoundResult.Done) onDone() }

    override suspend fun sendOnly(): RoundResult = round.sendOnly()
}
