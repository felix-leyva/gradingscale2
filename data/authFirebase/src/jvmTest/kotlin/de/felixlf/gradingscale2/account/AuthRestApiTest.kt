package de.felixlf.gradingscale2.account

import de.felixlf.gradingscale2.FakeSecretStore
import de.felixlf.gradingscale2.RecordingAntilog
import de.felixlf.gradingscale2.entities.models.account.AccountError
import de.felixlf.gradingscale2.entities.models.account.AccountIdToken
import io.github.aakira.napier.Napier
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.runBlocking
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@Suppress("ktlint:standard:function-naming")
class AuthRestApiTest {
    private val server = FakeAuthServer().apply { addUser("teacher@school.test") }
    private val api = AuthRestApi(server.engine, apiKey = "test-api-key", language = "de")
    private val logs = RecordingAntilog()

    @BeforeTest
    fun setUp() {
        Napier.base(logs)
    }

    @AfterTest
    fun tearDown() {
        Napier.takeLogarithm(logs)
    }

    private class ErrorCase(val name: String, val api: AuthRestApi, val error: AccountError)

    private fun answering(status: HttpStatusCode, body: String) =
        AuthRestApi(MockEngine { respond(body, status) }, apiKey = "test-api-key", language = "de")

    @Test
    fun request_shape() = runBlocking<Unit> {
        val signedIn = checkNotNull(api.signInWithPassword("teacher@school.test", FakeAuthServer.PASSWORD).getOrNull())
        api.sendVerificationEmail(signedIn.idToken)
        api.refresh(signedIn.refreshToken)

        val urls = server.requests.map { "${it.method.value} ${it.url.protocol.name}://${it.url.host}${it.url.encodedPath}" }
        assertEquals(
            listOf(
                "POST https://identitytoolkit.googleapis.com/v1/accounts:signInWithPassword",
                "POST https://identitytoolkit.googleapis.com/v1/accounts:sendOobCode",
                "POST https://securetoken.googleapis.com/v1/token",
            ),
            urls,
        )
        assertTrue(server.requests.all { it.url.parameters["key"] == "test-api-key" })
        assertEquals(listOf(null, "de", null), server.requests.map { it.headers["X-Firebase-Locale"] })
        assertEquals("true", server.fieldsOf(server.requests[0])["returnSecureToken"])
        assertEquals("application/x-www-form-urlencoded", server.requests[2].body.contentType?.withoutParameters().toString())
        assertEquals(
            mapOf("grant_type" to "refresh_token", "refresh_token" to signedIn.refreshToken),
            server.fieldsOf(server.requests[2]),
        )
    }

    @Test
    fun anonymous_sign_up_sends_no_credentials() = runBlocking<Unit> {
        assertTrue(api.signUpAnonymously().isRight())

        val request = server.requests.single()
        assertEquals("POST", request.method.value)
        assertEquals("identitytoolkit.googleapis.com", request.url.host)
        assertEquals("/v1/accounts:signUp", request.url.encodedPath)
        assertEquals("test-api-key", request.url.parameters["key"])
        assertEquals(mapOf("returnSecureToken" to "true"), server.fieldsOf(request))
    }

    @Test
    fun server_codes_and_timeouts_become_account_errors() = runBlocking<Unit> {
        val rejected = listOf(
            "TOO_MANY_ATTEMPTS_TRY_LATER : Try again later." to AccountError.TooManyAttempts,
            "RESET_PASSWORD_EXCEED_LIMIT" to AccountError.TooManyAttempts,
            "USER_DISABLED" to AccountError.UserDisabled,
            "INVALID_EMAIL" to AccountError.InvalidEmail,
            "PASSWORD_DOES_NOT_MEET_REQUIREMENTS : Missing password requirements" to AccountError.WeakPassword,
        ).map { (message, error) ->
            ErrorCase(message, answering(HttpStatusCode.BadRequest, """{"error":{"message":"$message"}}"""), error)
        }
        val timingOut = AuthRestApi(MockEngine { throw HttpRequestTimeoutException(it) }, apiKey = "test-api-key", language = "de")

        (rejected + ErrorCase("timeout", timingOut, AccountError.Offline)).forEach {
            assertEquals(it.error, it.api.signUp("teacher@school.test", FakeAuthServer.PASSWORD).leftOrNull()?.error, it.name)
        }
    }

    @Test
    fun answers_which_are_no_server_code_become_the_status() = runBlocking<Unit> {
        val unreadable = listOf(
            answering(HttpStatusCode.BadGateway, "<html>Bad gateway</html>") to "HTTP_502",
            answering(HttpStatusCode.BadRequest, """{"error":{"message":"API key not valid for teacher@school.test"}}""") to "HTTP_400",
        )

        unreadable.forEach { (api, code) ->
            val failure = api.refresh("token").leftOrNull()
            assertEquals(AccountError.Unexpected(code), failure?.error)
        }
        val garbled = answering(HttpStatusCode.OK, "secret-token is not json").refresh("token").leftOrNull()?.error
        assertFalse("secret-token" in garbled.toString())
    }

    @Test
    fun neither_tokens_nor_logs_show_secrets() = runBlocking<Unit> {
        val sut = testAccountService(server, FakeSecretStore())
        sut.signIn("teacher@school.test", "wrong-password")
        sut.signIn("teacher@school.test", FakeAuthServer.PASSWORD)
        sut.idToken(forceRefresh = true)
        server.isOffline = true
        sut.idToken(forceRefresh = true)

        val token = AccountIdToken("uid-1", "secret-value")
        assertFalse("secret-value" in token.toString())
        val secrets = listOf(FakeAuthServer.PASSWORD, "wrong-password", "-token-", "test-api-key")
        assertTrue(logs.lines.none { line -> secrets.any { it in line } }, "Secrets in logs: ${logs.lines}")
    }
}
