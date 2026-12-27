package de.felixlf.gradingscale2.sync

import arrow.core.getOrElse
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** One call of [round] at a time: two at once would disturb each other and end as [RoundResult.TryLater]. */
internal class SerialRounds(private val round: SyncRound) {
    private val mutex = Mutex()
    private val mutableProgress = MutableStateFlow(RoundProgress(last = null, isRunning = false))
    val progress: StateFlow<RoundProgress> = mutableProgress.asStateFlow()

    suspend fun run(): RoundResult = mutex.withLock {
        mutableProgress.update { it.copy(isRunning = true) }
        try {
            attempt("A sync round") { round.run() }.getOrElse { RoundResult.TryLater }
                .also { result -> mutableProgress.update { it.copy(last = result) } }
        } finally {
            mutableProgress.update { it.copy(isRunning = false) }
        }
    }

    /**
     * For the way to the background. A change recorded meanwhile is sent too, but only once more: moving a refused row to the
     * end of the queue makes a new entry as well. The results are not shown, because before the first download they can be
     * [RoundResult.FullResyncNeeded].
     */
    suspend fun sendOnly(newestEntry: () -> Long) = mutex.withLock {
        val entryBefore = newestEntry()
        send()
        if (newestEntry() > entryBefore) send()
    }

    private suspend fun send() {
        attempt("The last send") { round.sendOnly() }
    }
}
