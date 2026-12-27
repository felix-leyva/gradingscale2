package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.sync.device.BackgroundTime
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.withIndex
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

/** Screens save what is open when the app is hidden, on the same event that starts the last send. */
private val TIME_TO_SAVE = 500.milliseconds

/** Below the 30 s that iOS gives a hidden app. */
private val LONGEST_LAST_SEND = 25.seconds

/**
 * Syncs one account until cancelled. Hiding the app sends once more on every platform; on a phone the [RoundLoop] ends after
 * that, with its doorbell, and starts anew when the app is visible again.
 */
internal class SyncWorker(
    round: SyncRound,
    private val signals: WorkerSignals,
    private val backgroundTime: BackgroundTime,
    timeSource: TimeSource,
) {
    private val rounds = SerialRounds(round)
    private val loop = RoundLoop(rounds, signals, timeSource)
    private val isAwake = MutableStateFlow(false)

    val progress: StateFlow<RoundProgress> = rounds.progress

    suspend fun run(): Unit = coroutineScope {
        launch { followVisibility() }
        isAwake.collectLatest { if (it) loop.run() }
    }

    /** Visible again cancels a last send: the round that starts then settles whatever it left open. */
    private suspend fun followVisibility() = signals.visibility.isVisible.withIndex().collectLatest { (index, isVisible) ->
        if (isVisible) {
            isAwake.value = true
        } else {
            val hasJustBeenHidden = index > 0
            if (hasJustBeenHidden) sendLast()
            isAwake.value = signals.visibility.runsWhileHidden
        }
    }

    /**
     * A round that is running has part of the same time. What does not make it is settled at the next start. If a platform lets
     * out its own cancellation, [followVisibility] must go on: a phone would stay awake, with an open doorbell.
     */
    private suspend fun sendLast() {
        attempt("The time in the background") {
            backgroundTime.during {
                withTimeoutOrNull(LONGEST_LAST_SEND) {
                    delay(TIME_TO_SAVE)
                    rounds.sendOnly { signals.newestEntry.value }
                }
            }
        }
    }
}
