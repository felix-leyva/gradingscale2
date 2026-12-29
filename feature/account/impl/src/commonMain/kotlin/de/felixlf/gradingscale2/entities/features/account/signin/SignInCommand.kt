package de.felixlf.gradingscale2.entities.features.account.signin

/** The password travels in the command and is never stored; its commands are not data classes so it cannot be printed. */
internal sealed interface SignInCommand {
    data object ContinueWithEmail : SignInCommand

    data object ContinueWithGoogle : SignInCommand

    /** About the running sign-in in the browser, so also taken while busy. */
    sealed interface Browser : SignInCommand

    data object OpenBrowserAgain : Browser

    data object CancelBrowserSignIn : Browser

    data object ShowProviders : SignInCommand

    data object ShowSignIn : SignInCommand

    data object ShowCreateAccount : SignInCommand

    data object ShowForgotPassword : SignInCommand

    data class SetEmail(val email: String) : SignInCommand

    class SubmitSignIn(val password: String) : SignInCommand

    class SubmitCreateAccount(val password: String) : SignInCommand

    data object SubmitPasswordReset : SignInCommand

    data object ConfirmLinkOpened : SignInCommand

    data object ResendConfirmation : SignInCommand

    data object UseAnotherAddress : SignInCommand

    /** Leads to the window for it. Also without a confirmed address: a mistyped one can never be confirmed. */
    data object DeleteAccount : SignInCommand

    /** Only from [SignInStep.SignedIn]. */
    data object ShowSignInMethods : SignInCommand

    /** Only from [SignInStep.SignedIn], while there is something to show. Leads to the window for it. */
    data object ShowSyncChanges : SignInCommand

    /** Only from [SignInStep.SignedIn]. Local data is never touched. */
    data object SignOut : SignInCommand
}
