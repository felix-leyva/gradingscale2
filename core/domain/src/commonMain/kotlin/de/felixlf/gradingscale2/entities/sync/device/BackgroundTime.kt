package de.felixlf.gradingscale2.entities.sync.device

/** Asks the system for time after the app was hidden. */
fun interface BackgroundTime {
    /** Returns when [block] has ended. Cancels it when the system's time is over, and returns then too. */
    suspend fun during(block: suspend () -> Unit)
}
