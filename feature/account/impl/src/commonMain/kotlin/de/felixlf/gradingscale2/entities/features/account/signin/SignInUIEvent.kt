package de.felixlf.gradingscale2.entities.features.account.signin

internal sealed interface SignInUIEvent {
    /** There is nothing left to sign in to: close the window. Sent at most once. */
    data object Finished : SignInUIEvent
}
