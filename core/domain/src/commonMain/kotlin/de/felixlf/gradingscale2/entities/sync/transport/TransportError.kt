package de.felixlf.gradingscale2.entities.sync.transport

/** Without messages on purpose: exception texts can quote the URL, which carries the token. */
sealed interface TransportError {
    /** Signed out, session expired or user disabled. */
    data object SignInNeeded : TransportError

    /** The signed-in account is not the one this data belongs to. */
    data object OtherAccount : TransportError

    data object Unreachable : TransportError

    /** The server rejected the request: rules or an expired token, it does not say which. */
    data object Refused : TransportError

    data object BadAnswer : TransportError
}
