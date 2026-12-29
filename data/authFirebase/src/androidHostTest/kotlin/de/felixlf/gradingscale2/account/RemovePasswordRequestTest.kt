package de.felixlf.gradingscale2.account

import arrow.core.left
import arrow.core.right
import kotlinx.coroutines.test.runTest
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals

class RemovePasswordRequestTest {
    private val sent = mutableListOf<String>()

    private fun request(status: Int = 200, answer: String = "{}") = RemovePasswordRequest("the-key") { url, body ->
        sent.add("$url $body")
        HttpAnswer(status, answer)
    }

    private fun rejection(message: String) = """{"error":{"code":400,"message":"$message"}}"""

    /** `deleteAttribute` here would take the email with it. */
    @Test
    fun only_the_password_provider_is_deleted() = runTest {
        assertEquals(Unit.right(), request()("the-token"))

        assertEquals(
            listOf(
                "https://identitytoolkit.googleapis.com/v1/accounts:update?key=the-key " +
                    """{"idToken":"the-token","deleteProvider":["password"]}""",
            ),
            sent,
        )
    }

    @Test
    fun a_refusal_keeps_its_code_and_no_text() = runTest {
        val answer = request(400, rejection("CREDENTIAL_TOO_OLD_LOGIN_AGAIN : teacher@school.org"))

        assertEquals(SdkFailure("credential-too-old-login-again").left(), answer("token"))
    }

    @Test
    fun a_revoked_token_ends_the_session() = runTest {
        val failure = request(400, rejection("TOKEN_EXPIRED"))("token").leftOrNull()!!

        assertEquals(true, SdkFailureCodes.endsSession(failure))
    }

    @Test
    fun a_server_error_says_nothing_about_the_account() = runTest {
        assertEquals(SdkFailure("http-503").left(), request(503, rejection("USER_NOT_FOUND"))("token"))
        assertEquals(SdkFailure("too-many-requests").left(), request(429, rejection("USER_NOT_FOUND"))("token"))
    }

    @Test
    fun without_a_network_it_says_so() = runTest {
        val sut = RemovePasswordRequest("the-key") { _, _ -> throw IOException("unreachable") }

        assertEquals(SdkFailure("network-request-failed").left(), sut("token"))
    }
}
