package de.felixlf.gradingscale2.account

import de.felixlf.gradingscale2.entities.models.account.AccountError
import de.felixlf.gradingscale2.entities.models.account.ChangeSignInError
import de.felixlf.gradingscale2.entities.models.account.ConfirmSignInError
import de.felixlf.gradingscale2.entities.models.account.DeleteAccountError
import de.felixlf.gradingscale2.entities.models.account.ProviderSignInError

/** One vocabulary for the web (`auth/x-y`), Android and JVM (`ERROR_X_Y`) and iOS (numbers) spellings. */
internal object SdkFailureCodes {
    /** A call which needs a user found none. */
    const val NO_USER = "no-current-user"

    /** Our own code for a page which the teacher left without an answer; the web has others. */
    const val CANCELLED = "cancelled"

    /** Our own code for a device without a browser. */
    const val BROWSER_NOT_OPENED = "browser-not-opened"

    /** The web and iOS SDKs say it also when the server knows no such user. */
    const val USER_MISMATCH = "user-mismatch"

    /** The only answer to a deletion which proves that the account is gone. */
    const val USER_NOT_FOUND = "user-not-found"

    private const val USER_DISABLED = "user-disabled"
    private const val OTHER_SIGN_IN = "account-exists-with-different-credential"

    private val iosNumbers = mapOf(
        "17004" to "invalid-credential",
        "17005" to USER_DISABLED,
        "17007" to "email-already-in-use",
        "17008" to "invalid-email",
        "17009" to "wrong-password",
        "17010" to "too-many-requests",
        "17011" to USER_NOT_FOUND,
        "17012" to OTHER_SIGN_IN,
        "17014" to "requires-recent-login",
        "17015" to "provider-already-linked",
        "17016" to "no-such-provider",
        "17017" to "invalid-user-token",
        "17020" to "network-request-failed",
        "17021" to "user-token-expired",
        "17024" to USER_MISMATCH,
        "17025" to "credential-already-in-use",
        "17026" to "weak-password",
    )

    /** The answers which say the stored sign-in is no longer valid; anything else may pass by itself. */
    private val sessionEnding = setOf(
        "user-token-expired",
        USER_DISABLED,
        USER_NOT_FOUND,
        "invalid-refresh-token",
        "invalid-user-token",
        "token-expired",
    )

    /** All but [CANCELLED] are spelled as the SDKs', but come from our own way to Google's page (#279). */
    private val cancelled = setOf(CANCELLED, "popup-closed-by-user", "cancelled-popup-request", "user-cancelled")

    /** Adding or removing a way to sign in found it done already. */
    private val alreadyChanged = setOf("provider-already-linked", "no-such-provider")

    /** What a server that hides which addresses have an account says for a wrong password and for a missing user alike. */
    private val ambiguousCredential = setOf("invalid-credential", "invalid-login-credentials")

    /** Keeps [email] only where #104 shows it. */
    fun failure(rawCode: String, email: String? = null): SdkFailure {
        val code = iosNumbers[rawCode] ?: rawCode.removePrefix("auth/").removePrefix("ERROR_").lowercase().replace('_', '-')
        return SdkFailure(code, email.takeIf { code == OTHER_SIGN_IN })
    }

    fun endsSession(failure: SdkFailure): Boolean = failure.code in sessionEnding

    fun errorOf(failure: SdkFailure): AccountError = when (failure.code) {
        "invalid-credential", "invalid-login-credentials", "wrong-password", USER_NOT_FOUND -> AccountError.WrongCredentials
        "email-already-in-use" -> AccountError.EmailInUse
        "invalid-email" -> AccountError.InvalidEmail
        "weak-password", "password-does-not-meet-requirements" -> AccountError.WeakPassword
        USER_DISABLED -> AccountError.UserDisabled
        "too-many-requests" -> AccountError.TooManyAttempts
        "network-request-failed" -> AccountError.Offline
        else -> AccountError.Unexpected(failure.code)
    }

    fun providerErrorOf(failure: SdkFailure): ProviderSignInError = when (failure.code) {
        in cancelled -> ProviderSignInError.Cancelled
        "popup-blocked" -> ProviderSignInError.PopupBlocked
        BROWSER_NOT_OPENED -> ProviderSignInError.BrowserNotOpened
        OTHER_SIGN_IN -> ProviderSignInError.EmailHasOtherSignIn(failure.email)
        else -> ProviderSignInError.Failed(withoutPasswordError(failure))
    }

    fun isAlreadyChanged(failure: SdkFailure): Boolean = failure.code in alreadyChanged

    fun changeErrorOf(failure: SdkFailure): ChangeSignInError = when (failure.code) {
        in cancelled -> ChangeSignInError.Cancelled
        "popup-blocked" -> ChangeSignInError.PopupBlocked
        // The second one is what the REST request of Android's password removal answers
        "requires-recent-login", "credential-too-old-login-again" -> ChangeSignInError.NeedsFreshSignIn
        "credential-already-in-use", "email-already-in-use", OTHER_SIGN_IN -> ChangeSignInError.UsedByAnotherAccount
        else -> ChangeSignInError.Failed(errorOf(failure))
    }

    fun confirmErrorOf(failure: SdkFailure): ConfirmSignInError = ConfirmSignInError.Failed(errorOf(failure))

    /** The caller has to rule out first that [failure] is about the signed-in account. */
    fun googleConfirmErrorOf(failure: SdkFailure): ConfirmSignInError =
        if (speaksOfAnAccount(failure)) {
            ConfirmSignInError.OtherAccount
        } else {
            when (val error = providerErrorOf(failure)) {
                ProviderSignInError.Cancelled -> ConfirmSignInError.Cancelled
                ProviderSignInError.PopupBlocked -> ConfirmSignInError.PopupBlocked
                is ProviderSignInError.EmailHasOtherSignIn -> ConfirmSignInError.Failed(AccountError.Unexpected(failure.code))
                ProviderSignInError.BrowserNotOpened -> ConfirmSignInError.BrowserNotOpened
                ProviderSignInError.BrowserTimedOut -> ConfirmSignInError.BrowserTimedOut
                is ProviderSignInError.Failed -> ConfirmSignInError.Failed(error.error)
            }
        }

    /** The answers to a confirmation which are about an account, but not necessarily about the signed-in one. */
    fun speaksOfAnAccount(failure: SdkFailure): Boolean = endsSession(failure) || failure.code == USER_MISMATCH

    /** The answers to a confirmation after which the own account has to be asked about. */
    fun mayConcernOwnAccount(failure: SdkFailure): Boolean = speaksOfAnAccount(failure) || failure.code in ambiguousCredential

    /**
     * Null if the account is gone already. The other session-ending codes do not prove that: a changed password revokes
     * the sign-in too, and the web SDK gives one code for both.
     */
    fun deleteErrorOf(failure: SdkFailure): DeleteAccountError? = when (failure.code) {
        "requires-recent-login" -> DeleteAccountError.NeedsFreshSignIn
        NO_USER -> DeleteAccountError.Refused(AccountError.NotSignedIn)
        USER_DISABLED, "too-many-requests" -> DeleteAccountError.Refused(errorOf(failure))
        USER_NOT_FOUND -> null
        in sessionEnding -> DeleteAccountError.Unclear(AccountError.SessionExpired)
        else -> DeleteAccountError.Unclear(errorOf(failure))
    }

    /** Nobody typed a password here, so an error about one would only confuse. */
    private fun withoutPasswordError(failure: SdkFailure): AccountError = when (val error = errorOf(failure)) {
        AccountError.WrongCredentials, AccountError.EmailInUse, AccountError.WeakPassword -> AccountError.Unexpected(failure.code)
        else -> error
    }
}
