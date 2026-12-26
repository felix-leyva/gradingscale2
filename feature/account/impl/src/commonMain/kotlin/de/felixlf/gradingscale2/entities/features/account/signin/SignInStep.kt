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
}
