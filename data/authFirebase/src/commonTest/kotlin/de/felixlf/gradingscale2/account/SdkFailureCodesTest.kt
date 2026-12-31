package de.felixlf.gradingscale2.account

import de.felixlf.gradingscale2.entities.models.account.AccountError
import de.felixlf.gradingscale2.entities.models.account.ChangeSignInError
import de.felixlf.gradingscale2.entities.models.account.ConfirmSignInError
import de.felixlf.gradingscale2.entities.models.account.DeleteAccountError
import de.felixlf.gradingscale2.entities.models.account.ProviderSignInError
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SdkFailureCodesTest {
    private fun assertMaps(error: AccountError, vararg spellings: String) = spellings.forEach {
        assertEquals(error, SdkFailureCodes.errorOf(SdkFailureCodes.failure(it)), it)
    }

    @Test
    fun codes_of_all_platforms() {
        assertMaps(
            AccountError.WrongCredentials,
            "auth/invalid-credential", "ERROR_INVALID_CREDENTIAL", "17004",
            "auth/invalid-login-credentials", "ERROR_INVALID_LOGIN_CREDENTIALS",
            "auth/wrong-password", "ERROR_WRONG_PASSWORD", "17009",
            "auth/user-not-found", "ERROR_USER_NOT_FOUND", "17011",
        )
        assertMaps(AccountError.EmailInUse, "auth/email-already-in-use", "ERROR_EMAIL_ALREADY_IN_USE", "17007")
        assertMaps(AccountError.InvalidEmail, "auth/invalid-email", "ERROR_INVALID_EMAIL", "17008")
        assertMaps(AccountError.WeakPassword, "auth/weak-password", "ERROR_WEAK_PASSWORD", "17026")
        assertMaps(AccountError.WeakPassword, "auth/password-does-not-meet-requirements", "ERROR_PASSWORD_DOES_NOT_MEET_REQUIREMENTS")
        assertMaps(AccountError.UserDisabled, "auth/user-disabled", "ERROR_USER_DISABLED", "17005")
        assertMaps(AccountError.TooManyAttempts, "auth/too-many-requests", "ERROR_TOO_MANY_REQUESTS", "17010")
        assertMaps(AccountError.Offline, "auth/network-request-failed", "ERROR_NETWORK_REQUEST_FAILED", "17020")
        assertMaps(AccountError.Unexpected("17999"), "17999")
        assertMaps(AccountError.Unexpected("operation-not-allowed"), "auth/operation-not-allowed", "ERROR_OPERATION_NOT_ALLOWED")
    }

    private fun assertProviderMaps(error: ProviderSignInError, vararg spellings: String) = spellings.forEach {
        assertEquals(error, SdkFailureCodes.providerErrorOf(SdkFailureCodes.failure(it, email = "t@school.org")), it)
    }

    @Test
    fun provider_codes_of_all_platforms() {
        assertProviderMaps(
            ProviderSignInError.Cancelled,
            "cancelled",
            "auth/popup-closed-by-user",
            "auth/cancelled-popup-request",
            "auth/user-cancelled",
        )
        assertProviderMaps(ProviderSignInError.PopupBlocked, "auth/popup-blocked")
        assertProviderMaps(ProviderSignInError.BrowserNotOpened, "browser-not-opened")
        assertProviderMaps(
            ProviderSignInError.EmailHasOtherSignIn("t@school.org"),
            "auth/account-exists-with-different-credential",
            "ERROR_ACCOUNT_EXISTS_WITH_DIFFERENT_CREDENTIAL",
            "17012",
        )
        assertProviderMaps(ProviderSignInError.Failed(AccountError.Offline), "auth/network-request-failed", "17020")
        assertProviderMaps(ProviderSignInError.Failed(AccountError.UserDisabled), "auth/user-disabled", "ERROR_USER_DISABLED", "17005")
        assertProviderMaps(ProviderSignInError.Failed(AccountError.TooManyAttempts), "auth/too-many-requests", "17010")
        assertProviderMaps(ProviderSignInError.Failed(AccountError.Unexpected("no-activity")), "no-activity")
        assertProviderMaps(
            ProviderSignInError.Failed(AccountError.Unexpected("operation-not-allowed")),
            "auth/operation-not-allowed",
            "ERROR_OPERATION_NOT_ALLOWED",
        )
    }

    /** Nobody typed a password, so nothing may speak of one. */
    @Test
    fun provider_errors_never_speak_of_a_password() {
        mapOf(
            "auth/invalid-credential" to "invalid-credential",
            "17004" to "invalid-credential",
            "ERROR_WRONG_PASSWORD" to "wrong-password",
            "auth/user-not-found" to "user-not-found",
            "auth/email-already-in-use" to "email-already-in-use",
            "17007" to "email-already-in-use",
            "ERROR_WEAK_PASSWORD" to "weak-password",
        ).forEach { (spelling, code) ->
            assertProviderMaps(ProviderSignInError.Failed(AccountError.Unexpected(code)), spelling)
        }
    }

    /** The codes of google-signin.js and Android besides those which the SDK has too: nobody can do anything about them. */
    @Test
    fun own_google_codes_are_the_general_error_everywhere() {
        listOf("google-refused", "google-token-refused", "google-unavailable", "internal-error").forEach { code ->
            val failure = SdkFailureCodes.failure("auth/$code", email = "t@school.org")
            val error = AccountError.Unexpected(code)

            assertEquals(ProviderSignInError.Failed(error), SdkFailureCodes.providerErrorOf(failure))
            assertEquals(ConfirmSignInError.Failed(error), SdkFailureCodes.googleConfirmErrorOf(failure))
            assertEquals(ChangeSignInError.Failed(error), SdkFailureCodes.changeErrorOf(failure))
            assertFalse(SdkFailureCodes.endsSession(failure), code)
            assertFalse(SdkFailureCodes.mayConcernOwnAccount(failure), code)
            assertNull(failure.email, code)
        }
    }

    @Test
    fun address_is_kept_only_for_the_other_sign_in() {
        listOf("auth/network-request-failed", "cancelled", "ERROR_EMAIL_ALREADY_IN_USE", "17999")
            .forEach { assertNull(SdkFailureCodes.failure(it, email = "t@school.org").email, it) }
        assertEquals("t@school.org", SdkFailureCodes.failure("17012", email = "t@school.org").email)
        assertEquals(
            ProviderSignInError.EmailHasOtherSignIn(null),
            SdkFailureCodes.providerErrorOf(SdkFailureCodes.failure("17012")),
        )
    }

    @Test
    fun confirmation_codes_of_all_platforms() {
        fun assertGoogle(error: ConfirmSignInError, vararg spellings: String) = spellings.forEach {
            assertEquals(error, SdkFailureCodes.googleConfirmErrorOf(SdkFailureCodes.failure(it)), it)
        }

        fun assertPassword(error: AccountError, vararg spellings: String) = spellings.forEach {
            assertEquals(ConfirmSignInError.Failed(error), SdkFailureCodes.confirmErrorOf(SdkFailureCodes.failure(it)), it)
        }
        assertGoogle(ConfirmSignInError.OtherAccount, "auth/user-mismatch", "ERROR_USER_MISMATCH", "17024", "ERROR_USER_NOT_FOUND")
        assertGoogle(ConfirmSignInError.Cancelled, "cancelled", "auth/popup-closed-by-user", "auth/user-cancelled")
        assertGoogle(ConfirmSignInError.Cancelled, "auth/cancelled-popup-request")
        assertGoogle(ConfirmSignInError.PopupBlocked, "auth/popup-blocked")
        assertGoogle(ConfirmSignInError.BrowserNotOpened, "browser-not-opened")
        assertGoogle(ConfirmSignInError.Failed(AccountError.Offline), "auth/network-request-failed", "17020")
        assertGoogle(ConfirmSignInError.Failed(AccountError.Unexpected("invalid-credential")), "auth/invalid-credential", "17004")
        assertGoogle(
            ConfirmSignInError.Failed(AccountError.Unexpected("account-exists-with-different-credential")),
            "auth/account-exists-with-different-credential",
        )
        assertPassword(AccountError.WrongCredentials, "auth/invalid-credential", "ERROR_WRONG_PASSWORD", "17009")
        assertPassword(AccountError.Offline, "auth/network-request-failed", "17020")
        assertPassword(AccountError.TooManyAttempts, "auth/too-many-requests", "17010")
        assertPassword(AccountError.Unexpected("user-mismatch"), "auth/user-mismatch", "ERROR_USER_MISMATCH", "17024")
    }

    /** Null = the account is gone. A code that can also mean "revoked" is no proof of that. */
    @Test
    fun deletion_codes_of_all_platforms() {
        fun assertDelete(error: DeleteAccountError?, vararg spellings: String) = spellings.forEach {
            assertEquals(error, SdkFailureCodes.deleteErrorOf(SdkFailureCodes.failure(it)), it)
        }
        assertDelete(
            DeleteAccountError.Unclear(AccountError.SessionExpired),
            "auth/user-token-expired",
            "17021",
            "auth/invalid-refresh-token",
            "17017",
            "TOKEN_EXPIRED",
        )
        assertDelete(null, "ERROR_USER_NOT_FOUND", "17011")
        assertDelete(DeleteAccountError.NeedsFreshSignIn, "auth/requires-recent-login", "ERROR_REQUIRES_RECENT_LOGIN", "17014")
        assertDelete(DeleteAccountError.Refused(AccountError.UserDisabled), "auth/user-disabled", "ERROR_USER_DISABLED", "17005")
        assertDelete(DeleteAccountError.Refused(AccountError.TooManyAttempts), "auth/too-many-requests", "17010")
        assertDelete(DeleteAccountError.Refused(AccountError.NotSignedIn), SdkFailureCodes.NO_USER)
        assertDelete(DeleteAccountError.Unclear(AccountError.Offline), "auth/network-request-failed", "17020")
        assertDelete(DeleteAccountError.Unclear(AccountError.Unexpected("internal-error")), "auth/internal-error")
        assertDelete(DeleteAccountError.Unclear(AccountError.Unexpected("user-mismatch")), "auth/user-mismatch")
    }

    @Test
    fun session_ending_codes_of_all_platforms() {
        listOf(
            "auth/user-token-expired", "ERROR_USER_TOKEN_EXPIRED", "17021",
            "auth/user-disabled", "17005",
            "auth/user-not-found", "17011",
            "auth/invalid-refresh-token", "ERROR_INVALID_REFRESH_TOKEN",
            "auth/invalid-user-token", "ERROR_INVALID_USER_TOKEN", "17017",
            "TOKEN_EXPIRED",
        ).forEach { assertTrue(SdkFailureCodes.endsSession(SdkFailureCodes.failure(it)), it) }
        listOf("17010", "17020", "auth/internal-error", "auth/invalid-credential")
            .forEach { assertFalse(SdkFailureCodes.endsSession(SdkFailureCodes.failure(it)), it) }
    }

    @Test
    fun changing_the_ways_to_sign_in_has_errors_of_its_own() {
        val codes = mapOf(
            "auth/popup-closed-by-user" to ChangeSignInError.Cancelled,
            "auth/user-cancelled" to ChangeSignInError.Cancelled,
            "auth/popup-blocked" to ChangeSignInError.PopupBlocked,
            "17014" to ChangeSignInError.NeedsFreshSignIn,
            "ERROR_CREDENTIAL_ALREADY_IN_USE" to ChangeSignInError.UsedByAnotherAccount,
            "17025" to ChangeSignInError.UsedByAnotherAccount,
            "auth/email-already-in-use" to ChangeSignInError.UsedByAnotherAccount,
            "auth/weak-password" to ChangeSignInError.Failed(AccountError.WeakPassword),
            "CREDENTIAL_TOO_OLD_LOGIN_AGAIN" to ChangeSignInError.NeedsFreshSignIn,
            "auth/account-exists-with-different-credential" to ChangeSignInError.UsedByAnotherAccount,
        )

        codes.forEach { (code, error) -> assertEquals(error, SdkFailureCodes.changeErrorOf(SdkFailureCodes.failure(code)), code) }
    }

    @Test
    fun a_change_that_was_done_already_is_no_error() {
        listOf("auth/provider-already-linked", "ERROR_NO_SUCH_PROVIDER", "17015", "17016").forEach {
            assertTrue(SdkFailureCodes.isAlreadyChanged(SdkFailureCodes.failure(it)), it)
        }
        assertFalse(SdkFailureCodes.isAlreadyChanged(SdkFailureCodes.failure("ERROR_CREDENTIAL_ALREADY_IN_USE")))
    }
}
