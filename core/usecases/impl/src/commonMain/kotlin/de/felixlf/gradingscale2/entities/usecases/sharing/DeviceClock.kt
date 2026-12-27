package de.felixlf.gradingscale2.entities.usecases.sharing

/** Milliseconds since the epoch. */
internal fun interface DeviceClock {
    operator fun invoke(): Long
}
