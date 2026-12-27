package de.felixlf.gradingscale2.device

/** A system that lends a hidden app some time. */
internal interface SystemTime {
    /** Calls [onOver] on any thread. The time must be given back with [end] before that returns. Null: there is none. */
    fun begin(onOver: () -> Unit): ULong?

    /** Once for each id of [begin]. */
    fun end(id: ULong)
}
