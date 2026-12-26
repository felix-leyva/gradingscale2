package de.felixlf.gradingscale2.account

import de.felixlf.gradingscale2.entities.models.account.AccountError
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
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
}
