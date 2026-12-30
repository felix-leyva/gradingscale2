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

    /**
     * Signed in and confirmed: only for what there is to say about the sign-in. The account panel (#121) has the rest, and
     * the button leads there instead of here.
     */
    data object SignedIn : SignInStep
}
