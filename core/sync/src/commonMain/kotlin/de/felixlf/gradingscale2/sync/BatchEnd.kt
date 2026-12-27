package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.sync.transport.ServerMeta

/** How a batch left the outbox. [server] is the answer that proved it. */
internal sealed interface BatchEnd {
    val server: ServerMeta

    data class Arrived(override val server: ServerMeta) : BatchEnd

    /**
     * It can never land any more and its rows are pending again. [reason] is what stops every batch now; null if there is
     * none, so that a row of this one is at fault or was out of date.
     */
    data class GivenUp(override val server: ServerMeta, val reason: PushResult?) : BatchEnd
}
