package de.felixlf.gradingscale2.sync

/** [last] is null before the first round has ended. */
internal data class RoundProgress(val last: RoundResult?, val isRunning: Boolean)
