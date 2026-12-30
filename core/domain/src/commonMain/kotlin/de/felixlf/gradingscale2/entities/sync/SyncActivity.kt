package de.felixlf.gradingscale2.entities.sync

import kotlin.time.Instant

/**
 * [lastSynced] is in memory only: a time from before the restart would suggest that this run has synced. Wall clock, because a
 * `TimeMark` may stand still while the device sleeps; a time in the future (clock set back) reads "just now".
 */
data class SyncActivity(val isRunning: Boolean, val lastSynced: Instant?)
