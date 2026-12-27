package de.felixlf.gradingscale2.sync

/** A cancellation that nobody asked for, as an ordinary failure. A class of its own, because only its name is logged. */
internal class StrayCancellation(cause: Throwable) : IllegalStateException("Cancelled from inside", cause)
