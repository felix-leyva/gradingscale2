package de.felixlf.gradingscale2.network.sync

/** What the database sends on an event stream, reduced to what the doorbell does with it. */
internal enum class StreamEvent {
    Changed,
    KeepAlive,

    /** The token is no longer taken: the next connection needs a fresh one. */
    Unauthorized,

    /** The server ended the subscription, for example after a rules change. */
    Cancelled,
    ;

    companion object {
        fun of(name: String?): StreamEvent = when (name) {
            "put", "patch" -> Changed
            "auth_revoked" -> Unauthorized
            "cancel" -> Cancelled
            else -> KeepAlive
        }
    }
}
