package de.felixlf.gradingscale2.entities.features.account.methods

import de.felixlf.gradingscale2.entities.models.account.AccountProvider

internal sealed interface SignInMethodsStep {
    data object Loading : SignInMethodsStep

    /** The ways could not be read, so none is shown: a wrong list would invite a wrong tap. */
    data object Unreadable : SignInMethodsStep

    data object List : SignInMethodsStep

    data object AddPassword : SignInMethodsStep

    data class ConfirmRemoval(val provider: AccountProvider) : SignInMethodsStep

    /** The server wants a recent sign-in before the ways are changed. */
    data object ConfirmSignIn : SignInMethodsStep
}
