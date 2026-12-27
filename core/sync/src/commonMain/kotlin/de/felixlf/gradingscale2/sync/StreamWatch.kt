package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.sync.transport.DoorbellSignal

/** What the doorbell said since the last round began. Not thread-safe: it belongs to one coroutine. */
internal class StreamWatch {
    var health = StreamHealth.Down
        private set

    /** Any ring. The first one of a connection proves only that the server is there. */
    var hasRung = false
        private set

    /** A ring on a stream that was connected already: somebody wrote something. */
    var hasNews = false
        private set

    fun onSignal(signal: DoorbellSignal) = when (signal) {
        DoorbellSignal.Rang -> onRing()
        DoorbellSignal.Lost -> health = StreamHealth.Down
    }

    fun onRoundBegins() {
        if (health == StreamHealth.JustConnected) health = StreamHealth.Up
        hasRung = false
        hasNews = false
    }

    private fun onRing() {
        hasRung = true
        if (health == StreamHealth.Down) health = StreamHealth.JustConnected else hasNews = true
    }
}
