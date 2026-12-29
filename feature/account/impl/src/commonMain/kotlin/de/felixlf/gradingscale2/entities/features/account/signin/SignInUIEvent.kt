package de.felixlf.gradingscale2.entities.features.account.signin

import de.felixlf.gradingscale2.entities.features.account.methods.SignInMethodsEntry

internal sealed interface SignInUIEvent {
    /** Signed in, or signed out: close the window. Sent at most once. */
    data object Finished : SignInUIEvent

    /** Instead of [Finished]: the teacher asked for it, or the account signed in to is half deleted. */
    data object DeleteAccount : SignInUIEvent

    /** Instead of [Finished]: the window goes on with the ways to sign in. */
    data class ShowSignInMethods(val entry: SignInMethodsEntry) : SignInUIEvent

    /** Instead of [Finished]: the teacher asked for "What sync changed". */
    data object ShowSyncChanges : SignInUIEvent
}
