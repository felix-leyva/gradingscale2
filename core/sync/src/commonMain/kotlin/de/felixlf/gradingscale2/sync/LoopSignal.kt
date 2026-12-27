package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.sync.transport.DoorbellSignal
import kotlin.time.TimeMark

/** What can end the wait of a [RoundLoop]. */
internal sealed interface LoopSignal {
    /** "Sync now", or the device has a network again. */
    data object Start : LoopSignal

    data class Doorbell(val signal: DoorbellSignal) : LoopSignal

    /** [at], because the loop may read it only after a long round. */
    data class Entry(val newestEntry: Long, val at: TimeMark) : LoopSignal

    data class Visibility(val isVisible: Boolean) : LoopSignal
}
