package de.felixlf.gradingscale2.spike.s0

import kotlin.time.Duration

/**
 * How one stream is read.
 *
 * [until] ends the reading once the expected events arrived, [idleLimit] is the watchdog the app
 * would need where the engine reports no stall, and [onFirstEvent] makes the change to be observed.
 */
data class Scenario(
    val limit: Duration,
    val idleLimit: Duration? = null,
    val onFirstEvent: suspend () -> Unit = {},
    val onObservation: suspend (Observation) -> Unit = {},
    val until: (List<Observation>) -> Boolean = { false },
)
