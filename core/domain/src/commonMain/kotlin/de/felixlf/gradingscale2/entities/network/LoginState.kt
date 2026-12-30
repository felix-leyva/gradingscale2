package de.felixlf.gradingscale2.entities.network

enum class LoginState {
    /** The server said that there is no such user. */
    Gone,
    Exists,

    /** Offline, revoked, disabled, another account, or the web, whose SDK has one code for "gone" and "revoked". */
    Unclear,
}
