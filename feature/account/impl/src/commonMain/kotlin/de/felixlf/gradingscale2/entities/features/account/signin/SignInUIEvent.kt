package de.felixlf.gradingscale2.entities.features.account.signin

internal sealed interface SignInUIEvent {
    /** Signed in, or signed out: close the window. Sent at most once. */
    data object Finished : SignInUIEvent
}
