package de.felixlf.gradingscale2.entities.sync.transport

sealed interface DoorbellSignal {
    /** Something was written since the last signal, or the stream just connected. */
    data object Rang : DoorbellSignal

    /** No stream at the moment, so changes are only seen by asking (§6.5). */
    data object Lost : DoorbellSignal
}
