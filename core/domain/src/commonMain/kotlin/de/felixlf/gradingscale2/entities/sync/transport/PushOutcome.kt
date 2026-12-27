package de.felixlf.gradingscale2.entities.sync.transport

sealed interface PushOutcome {
    data object Committed : PushOutcome

    /**
     * The server rejected this request and wrote nothing of it. It does not say why. An earlier copy of the same batch
     * may still have landed (a resend after [Unclear], or an HTTP engine which repeats), so read the ack first (§4.3).
     */
    data object Refused : PushOutcome

    /** It may or may not have been written; only the ack tells (§4.2). */
    data object Unclear : PushOutcome

    /** Nothing left the device. */
    data class NotSent(val error: TransportError) : PushOutcome
}
