package de.felixlf.gradingscale2.account

import de.felixlf.gradingscale2.entities.models.account.AccountSession
import de.felixlf.gradingscale2.entities.network.LoginState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

private const val EMAIL = "ana@school.org"
private const val UID = "uid-$EMAIL"

@OptIn(ExperimentalCoroutinesApi::class)
class SdkLoginStateTest {
    private val gateway = FakeAccountGateway().apply {
        register("other@school.org", "secret2")
        register(EMAIL, "secret1")
    }

    private suspend fun TestScope.signedIn(): SdkAccountService {
        val service = SdkAccountService(
            gateway,
            FakeSignedInAccountDao(),
            CoroutineScope(backgroundScope.coroutineContext + UnconfinedTestDispatcher(testScheduler)),
        )
        assertTrue(service.signIn(EMAIL, "secret1").isRight())
        gateway.calls.clear()
        return service
    }

    private fun answer(call: String, code: String?) {
        if (code == null) gateway.failures -= call else gateway.failures[call] = code
    }

    @Test
    fun `only no such user means gone, and the session stays`() = runTest {
        val service = signedIn()
        val answers = mapOf(
            "user-not-found" to LoginState.Gone,
            "ERROR_USER_NOT_FOUND" to LoginState.Gone,
            "17011" to LoginState.Gone,
            "INVALID_REFRESH_TOKEN" to LoginState.Unclear,
            "auth/user-token-expired" to LoginState.Unclear,
            "TOKEN_EXPIRED" to LoginState.Unclear,
            "invalid-user-token" to LoginState.Unclear,
            "user-disabled" to LoginState.Unclear,
            "too-many-requests" to LoginState.Unclear,
            "network-request-failed" to LoginState.Unclear,
            "firebaseexception" to LoginState.Unclear,
            null to LoginState.Exists,
        )
        answers.forEach { (code, expected) ->
            answer("reload", code)
            assertEquals(expected, service.loginState(UID), "$code")
            assertIs<AccountSession.SignedIn>(service.session.value)
        }
        assertEquals(List(answers.size) { "reload" }, gateway.calls)
    }

    @Test
    fun `an SDK that drops the user on its own changes nothing in the answer`() = runTest {
        val service = signedIn()
        gateway.dropsUserOnFailure = true
        answer("reload", "user-not-found")

        assertEquals(LoginState.Gone, service.loginState(UID))
        assertIs<AccountSession.SignInExpired>(service.session.value)
    }

    @Test
    fun `nothing is sent about another account or without one`() = runTest {
        val service = signedIn()
        assertEquals(LoginState.Unclear, service.loginState("uid-other@school.org"))
        service.signOut()
        assertEquals(LoginState.Unclear, service.loginState(UID))
        assertEquals(emptyList(), gateway.calls)
    }

    /** What the Android SDK does (#101): the renewal has no code for a deleted account, and the next reload has. */
    @Test
    fun `a renewal that ends the session keeps the proof of the reload after it`() = runTest {
        val service = signedIn()
        answer("token true", "INVALID_REFRESH_TOKEN")
        answer("reload", "ERROR_USER_NOT_FOUND")

        assertTrue(service.idToken(forceRefresh = true).isLeft())

        assertIs<AccountSession.SignInExpired>(service.session.value)
        assertEquals(LoginState.Gone, service.loginState(UID))
        assertEquals(LoginState.Unclear, service.loginState("uid-other@school.org"))
    }

    @Test
    fun `an invalid refresh token alone proves nothing`() = runTest {
        listOf("INVALID_REFRESH_TOKEN", "user-token-expired", "network-request-failed", "user-disabled", null).forEach { reload ->
            val service = signedIn()
            answer("token true", "INVALID_REFRESH_TOKEN")
            answer("reload", reload)

            assertTrue(service.idToken(forceRefresh = true).isLeft())

            assertIs<AccountSession.SignInExpired>(service.session.value)
            assertEquals(LoginState.Unclear, service.loginState(UID), "$reload")
            gateway.failures.clear()
        }
    }

    /** iOS drops the user as soon as it hears it, so nobody can ask again. */
    @Test
    fun `without a user left the failure itself counts, if it says no such user`() = runTest {
        gateway.dropsUserOnFailure = true
        mapOf("17011" to LoginState.Gone, "17021" to LoginState.Unclear, "INVALID_REFRESH_TOKEN" to LoginState.Unclear)
            .forEach { (code, expected) ->
                val service = signedIn()
                answer("token true", code)

                assertTrue(service.idToken(forceRefresh = true).isLeft())
                assertEquals(expected, service.loginState(UID), code)
                gateway.failures.clear()
            }
    }

    /** This is how opening the account panel finds out: it reads the ways to sign in. */
    @Test
    fun `a reload that ends the session keeps the proof`() = runTest {
        val service = signedIn()
        gateway.dropsUserOnFailure = true
        answer("reload", "ERROR_USER_NOT_FOUND")

        assertTrue(service.signInMethods().isLeft())
        assertEquals(LoginState.Gone, service.loginState(UID))
    }

    @Test
    fun `the next sign-in drops the proof`() = runTest {
        val service = signedIn()
        answer("token true", "INVALID_REFRESH_TOKEN")
        answer("reload", "ERROR_USER_NOT_FOUND")
        service.idToken(forceRefresh = true)
        assertEquals(LoginState.Gone, service.loginState(UID))

        gateway.failures.clear()
        assertTrue(service.signIn(EMAIL, "secret1").isRight())
        assertEquals(LoginState.Exists, service.loginState(UID))
        answer("token true", "user-token-expired")
        service.idToken(forceRefresh = true)

        assertEquals(LoginState.Unclear, service.loginState(UID))
        assertFalse(service.session.value is AccountSession.SignedIn)
    }
}
