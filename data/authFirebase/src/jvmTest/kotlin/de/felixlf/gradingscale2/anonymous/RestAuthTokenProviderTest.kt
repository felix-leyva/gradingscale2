package de.felixlf.gradingscale2.anonymous

import de.felixlf.gradingscale2.FakeSecretStore
import de.felixlf.gradingscale2.RecordingAntilog
import de.felixlf.gradingscale2.account.FakeAuthServer
import de.felixlf.gradingscale2.account.FakeClock
import de.felixlf.gradingscale2.account.testAccountService
import de.felixlf.gradingscale2.entities.models.account.AccountError
import de.felixlf.gradingscale2.entities.models.account.AccountSession
import de.felixlf.gradingscale2.secrets.SecretStoreError
import io.github.aakira.napier.Napier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

@Suppress("ktlint:standard:function-naming")
class RestAuthTokenProviderTest {
    private val server = FakeAuthServer()
    private val logs = RecordingAntilog()

    @BeforeTest
    fun setUp() {
        Napier.base(logs)
    }

    @AfterTest
    fun tearDown() {
        Napier.takeLogarithm(logs)
    }

    private val signUps: Int get() = server.methods.count { it == "signUp" }

    @Test
    fun startup_is_silent() {
        val app = AnonymousApp(server, FakeSecretStore())
        // Never advanced: whatever the provider launches at construction stays visible as a child
        val scope = CoroutineScope(Job() + StandardTestDispatcher())

        RestAuthTokenProvider(app.auth, scope) {}

        assertEquals(0, scope.coroutineContext.job.children.count())
        assertTrue(server.requests.isEmpty())
    }

    @Test
    fun first_launch_signs_up_once() = runBlocking<Unit> {
        val app = AnonymousApp(server, FakeSecretStore())

        val refreshed = async { app.provider.refreshToken() }
        app.firstToken()

        assertEquals("uid-1", server.uidOf(refreshed.await().getOrThrow()))
        assertEquals(1, signUps)
    }

    @Test
    fun offline_first_launch_publishes_nothing_until_a_refresh_signs_up() = runBlocking<Unit> {
        server.isOffline = true
        val app = AnonymousApp(server, FakeSecretStore())

        assertNull(app.token)
        app.settle()
        assertNull(app.token)
        assertTrue(app.provider.refreshToken().isFailure)

        server.isOffline = false
        val token = app.provider.refreshToken().getOrThrow()
        app.settle()

        assertEquals(token, app.token)
        assertEquals(1, server.users.size)
    }

    @Test
    fun id_token_is_renewed_within_five_minutes_of_expiry() = runBlocking<Unit> {
        val clock = FakeClock()
        val app = AnonymousApp(server, FakeSecretStore(), clock)
        val user = checkNotNull(app.auth.signInAnonymously())
        val first = user.getIdToken(forceRefresh = false)

        clock.advance(3299.seconds)
        assertEquals(first, user.getIdToken(forceRefresh = false))
        clock.advance(1.seconds)

        assertNotEquals(first, user.getIdToken(forceRefresh = false))
    }

    @Test
    fun without_an_api_key_nothing_is_requested() = runBlocking<Unit> {
        listOf("", "  ").forEach { apiKey ->
            var created = 0
            val auth = anonymousAuthOrNull(apiKey) { AnonymousApp(server, FakeSecretStore()).auth.also { created++ } }
            val provider = RestAuthTokenProvider(auth, CoroutineScope(Job())) {}

            assertNull(provider.getTokenFlow().value)
            assertTrue(provider.refreshToken().isFailure)
            assertEquals(0, created)
        }
        assertTrue(server.requests.isEmpty())
        val app = AnonymousApp(server, FakeSecretStore())
        assertEquals(app.auth, anonymousAuthOrNull("key") { app.auth })
    }

    @Test
    fun expired_account_keeps_anonymous() = runBlocking<Unit> {
        val teacher = server.addUser("teacher@school.test")
        val account = testAccountService(server, FakeSecretStore())
        assertTrue(account.signIn(teacher.email, FakeAuthServer.PASSWORD).isRight())
        val app = AnonymousApp(server, FakeSecretStore())
        val anonymous = checkNotNull(server.uidOf(app.firstToken()))
        server.refreshRejections[teacher.uid] = FakeAuthServer.Rejection(400, "TOKEN_EXPIRED")

        assertEquals(AccountError.SessionExpired, account.idToken(forceRefresh = true).leftOrNull())
        assertIs<AccountSession.SignInExpired>(account.session.value)
        assertEquals(AccountError.SessionExpired, account.idToken().leftOrNull())

        assertEquals(anonymous, server.uidOf(app.provider.refreshToken().getOrThrow()))
        assertEquals(1, signUps)
    }

    @Test
    fun logs_hold_no_token() = runBlocking<Unit> {
        val app = AnonymousApp(server, FakeSecretStore())
        val uid = checkNotNull(server.uidOf(app.firstToken()))
        server.isOffline = true
        app.provider.refreshToken()
        server.isOffline = false
        server.isGarbled = true
        app.provider.refreshToken()
        server.isGarbled = false
        listOf(500 to "BACKEND_ERROR", 400 to "PROJECT_NUMBER_MISMATCH : refresh-token-9", 400 to "TOKEN_EXPIRED").forEach {
            server.refreshRejections[uid] = FakeAuthServer.Rejection(it.first, it.second)
            app.provider.refreshToken()
            app.settle()
        }
        val unwritable = SecretStoreError.WriteFailed(IllegalStateException("refresh-token-9"))
        AnonymousApp(server, FakeSecretStore(failure = unwritable)).firstToken()
        server.rejections["signUp"] = FakeAuthServer.Rejection(400, "ADMIN_ONLY_OPERATION")
        AnonymousApp(server, FakeSecretStore()).apply { provider.getTokenFlow() }.settle()

        assertTrue(logs.lines.any { "Anonymous session not stored: WriteFailed" in it }, "${logs.lines}")
        assertTrue(logs.lines.any { "ADMIN_ONLY_OPERATION" in it }, "${logs.lines}")
        val secrets = listOf("-token", "test-api-key")
        assertTrue(logs.lines.none { line -> secrets.any { it in line } }, "Secrets in logs: ${logs.lines}")
    }
}
