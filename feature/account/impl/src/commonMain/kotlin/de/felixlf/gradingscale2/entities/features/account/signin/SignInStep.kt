package de.felixlf.gradingscale2.entities.features.account.signin

internal sealed interface SignInStep {
    /** The stored session is still being read. */
    data object Loading : SignInStep

    data object Providers : SignInStep

    data object EmailSignIn : SignInStep

    data object CreateAccount : SignInStep

    data object ForgotPassword : SignInStep

    data object ResetSent : SignInStep

    data class CheckInbox(val mail: ConfirmationMail) : SignInStep

    /** The address has an account already; signing in the way it has leads to adding the other one to it (v2 05). */
    data class AlreadyHasAccount(val way: ExistingWay, val address: String) : SignInStep

    /** Opened while already signed in. Interim: the account panel of #121 replaces it. */
    data object SignedIn : SignInStep
}
