package de.felixlf.gradingscale2.account

import de.felixlf.gradingscale2.entities.models.account.AccountError
import de.felixlf.gradingscale2.entities.models.account.ProviderSignInError

/** One vocabulary for the web (`auth/x-y`), Android and JVM (`ERROR_X_Y`) and iOS (numbers) spellings. */
internal object SdkFailureCodes {
    /** A call which needs a user found none. */
    const val NO_USER = "no-current-user"

    /** Our own code for a dialog that the teacher closed; the web SDK has its own. */
    const val CANCELLED = "cancelled"

    private const val OTHER_SIGN_IN = "account-exists-with-different-credential"

    private val iosNumbers = mapOf(
        "17004" to "invalid-credential",
        "17005" to "user-disabled",
        "17007" to "email-already-in-use",
        "17008" to "invalid-email",
        "17009" to "wrong-password",
        "17010" to "too-many-requests",
        "17011" to "user-not-found",
        "17012" to OTHER_SIGN_IN,
        "17017" to "invalid-user-token",
        "17020" to "network-request-failed",
        "17021" to "user-token-expired",
        "17026" to "weak-password",
    )

    /** The answers which say the stored sign-in is no longer valid; anything else may pass by itself. */
    private val sessionEnding = setOf(
        "user-token-expired",
        "user-disabled",
        "user-not-found",
        "invalid-refresh-token",
        "invalid-user-token",
        "token-expired",
    )

    /** Keeps [email] only where #104 shows it. */
    fun failure(rawCode: String, email: String? = null): SdkFailure {
        val code = iosNumbers[rawCode] ?: rawCode.removePrefix("auth/").removePrefix("ERROR_").lowercase().replace('_', '-')
        return SdkFailure(code, email.takeIf { code == OTHER_SIGN_IN })
    }

    fun endsSession(failure: SdkFailure): Boolean = failure.code in sessionEnding

    fun errorOf(failure: SdkFailure): AccountError = when (failure.code) {
        "invalid-credential", "invalid-login-credentials", "wrong-password", "user-not-found" -> AccountError.WrongCredentials
        "email-already-in-use" -> AccountError.EmailInUse
        "invalid-email" -> AccountError.InvalidEmail
        "weak-password", "password-does-not-meet-requirements" -> AccountError.WeakPassword
        "user-disabled" -> AccountError.UserDisabled
        "too-many-requests" -> AccountError.TooManyAttempts
        "network-request-failed" -> AccountError.Offline
        else -> AccountError.Unexpected(failure.code)
    }

    fun providerErrorOf(failure: SdkFailure): ProviderSignInError = when (failure.code) {
        CANCELLED, "popup-closed-by-user", "cancelled-popup-request", "user-cancelled" -> ProviderSignInError.Cancelled
        "popup-blocked" -> ProviderSignInError.PopupBlocked
        OTHER_SIGN_IN -> ProviderSignInError.EmailHasOtherSignIn(failure.email)
        else -> ProviderSignInError.Failed(withoutPasswordError(failure))
    }

    /** Nobody typed a password here, so an error about one would only confuse. */
    private fun withoutPasswordError(failure: SdkFailure): AccountError = when (val error = errorOf(failure)) {
        AccountError.WrongCredentials, AccountError.EmailInUse, AccountError.WeakPassword -> AccountError.Unexpected(failure.code)
        else -> error
    }
}
