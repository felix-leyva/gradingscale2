package de.felixlf.gradingscale2.network.sharing

import kotlin.math.absoluteValue
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeMark
import kotlin.time.TimeSource

/**
 * The server takes one share per identity in [LIMIT] and does not let a client read when the last one was. This
 * instance remembers its own, which also covers a share removed right after publishing.
 */
internal class RecentPublish(private val timeSource: TimeSource, private val now: () -> Long) {
    private var last: Publish? = null

    fun note(uid: String) {
        last = Publish(uid, timeSource.markNow())
    }

    fun wasJustNow(uid: String): Boolean = last?.let { it.uid == uid && it.mark.elapsedNow() < LIMIT } == true

    /** Browsers hide the server's `Date` header; a device clock which is far off then claims nothing. */
    fun isWithinLimit(createdAt: Long, serverTime: Long?): Boolean =
        ((serverTime ?: now()) - createdAt).absoluteValue < LIMIT.inWholeMilliseconds

    private class Publish(val uid: String, val mark: TimeMark)

    private companion object {
        val LIMIT = 30.seconds
    }
}
