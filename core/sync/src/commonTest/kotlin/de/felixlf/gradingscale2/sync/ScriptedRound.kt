package de.felixlf.gradingscale2.sync

import kotlinx.coroutines.delay
import kotlin.test.assertFalse
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

/** Answers with [nextResults], then always with [result], and notes at which moment of the virtual time it was called. */
class ScriptedRound(private val now: () -> Long) : SyncRound {
    var result: RoundResult = RoundResult.Done
    val nextResults = ArrayDeque<RoundResult>()
    var duration: Duration = Duration.ZERO
    var sendDuration: Duration = Duration.ZERO

    /** Thrown instead of an answer, once. */
    var failure: Throwable? = null

    val runs = mutableListOf<Duration>()
    val sends = mutableListOf<Duration>()
    var finishedRuns = 0
        private set
    var finishedSends = 0
        private set
    private var isBusy = false

    override suspend fun run(): RoundResult {
        runs += now().milliseconds
        exclusively(duration)
        finishedRuns++
        return nextResults.removeFirstOrNull() ?: result
    }

    /** Never the scripted result: the worker must not look at it. */
    override suspend fun sendOnly(): RoundResult {
        sends += now().milliseconds
        exclusively(sendDuration)
        finishedSends++
        return RoundResult.FullResyncNeeded
    }

    private suspend fun exclusively(duration: Duration) {
        assertFalse(isBusy, "Two calls of one round at once")
        isBusy = true
        try {
            delay(duration)
            failure?.let {
                failure = null
                throw it
            }
        } finally {
            isBusy = false
        }
    }
}
