package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.sync.store.SyncQueue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeMark

private val QUIET = 1.5.seconds

/** Steady grading would otherwise hold sync back for the whole lesson. */
private val LONGEST_COLLECTING = 10.seconds

/**
 * Collects quick changes into one round. Only an entry above the highest id seen so far can be a change of the teacher
 * ([SyncQueue.newestEntry]); a mark of the engine looks the same. Not thread-safe: it belongs to one coroutine.
 */
internal class LocalChangeWatch(private var newestEntry: Long) {
    private var first: TimeMark? = null
    private var last: TimeMark? = null

    fun onEntry(entry: Long, at: TimeMark) {
        if (entry <= newestEntry) return
        newestEntry = entry
        first = first ?: at
        last = at
    }

    /** The round sends what is recorded by now. */
    fun onRoundBegins() {
        first = null
        last = null
    }

    /** Until the changes should be sent, zero or less if that time is over. Infinite without a change. */
    fun remaining(): Duration = minOf(first.untilAfter(LONGEST_COLLECTING), last.untilAfter(QUIET))

    private fun TimeMark?.untilAfter(wait: Duration): Duration = this?.let { wait - it.elapsedNow() } ?: Duration.INFINITE
}
