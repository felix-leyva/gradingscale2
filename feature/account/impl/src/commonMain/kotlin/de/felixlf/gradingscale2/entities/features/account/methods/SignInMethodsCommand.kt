package de.felixlf.gradingscale2.entities.features.account.methods

import de.felixlf.gradingscale2.entities.features.account.signin.SignInCommand
import de.felixlf.gradingscale2.entities.models.account.AccountProvider

/** Commands that carry a password are not data classes, so that it cannot be printed. */
internal sealed interface SignInMethodsCommand {
    /** Sent by the window when it appears; only the first one does something. */
    data class Open(val entry: SignInMethodsEntry) : SignInMethodsCommand

    /** About the running confirmation in the browser, so also taken while busy. */
    sealed interface Browser : SignInMethodsCommand

    data object OpenBrowserAgain : Browser

    data object CancelBrowserSignIn : Browser

    data object Retry : SignInMethodsCommand

    data object ShowAddPassword : SignInMethodsCommand

    class SubmitPassword(val password: String) : SignInMethodsCommand

    /** Must reach the port within the click, like [SignInCommand.ContinueWithGoogle]. */
    data object AddGoogle : SignInMethodsCommand

    data class AskRemoval(val provider: AccountProvider) : SignInMethodsCommand

    data object Remove : SignInMethodsCommand

    data object BackToList : SignInMethodsCommand

    class ConfirmWithPassword(val password: String) : SignInMethodsCommand

    /** Must reach the port within the click. */
    data object ConfirmWithGoogle : SignInMethodsCommand
}
