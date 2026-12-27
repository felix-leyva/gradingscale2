package de.felixlf.gradingscale2.sync

/** Sends what changed on this device. Nothing counts as sent before the server's ack names the batch (§4.2). */
interface PushChanges {
    /** Settles a batch in flight. [PushResult.Done]: none is left, so a pull may start (#115). Else it is still open, and why. */
    suspend fun resolve(): PushResult

    /** Resolves, then sends until nothing can be sent. One attempt per step: the caller waits and calls again (#115). */
    suspend fun push(): PushResult
}
