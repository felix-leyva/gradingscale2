package de.felixlf.gradingscale2.sync

/** How far the doorbell can be trusted to report the changes of other devices. */
internal enum class StreamHealth {
    Down,

    /** Its first ring says only "connected". A stream that dies after each ring must not cause a round every 2 s. */
    JustConnected,

    /** A round began after it was connected, so nothing was missed in between. */
    Up,
}
