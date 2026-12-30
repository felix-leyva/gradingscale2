package de.felixlf.gradingscale2.account

import de.felixlf.gradingscale2.entities.models.account.AccountSession
import de.felixlf.gradingscale2.entities.network.LoginState
import de.felixlf.gradingscale2.secrets.EncryptedFileSecretStore
import de.felixlf.gradingscale2.secrets.FakeKeyProtector
import kotlinx.coroutines.runBlocking
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

private const val EMAIL = "ana@school.org"
private const val UID = "uid-2"

@Suppress("ktlint:standard:function-naming")
class RestLoginStateTest {
    private val folder = Files.createTempDirectory("login-state")
    private val server = FakeAuthServer().apply {
        addUser("other@school.org")
        addUser(EMAIL)
    }

    @AfterTest
    fun tearDown() {
        folder.toFile().deleteRecursively()
    }

    private fun service() = testAccountService(server, EncryptedFileSecretStore(folder.resolve("account.bin"), listOf(FakeKeyProtector())))

    private suspend fun signedIn() = service().also {
        assertTrue(it.signIn(EMAIL, FakeAuthServer.PASSWORD).isRight())
        server.requests.clear()
    }

    private fun deletedElsewhere() = server.users.removeAll { it.email == EMAIL }

    private fun rejecting(method: String, code: String, status: Int = 400) {
        server.rejections[method] = FakeAuthServer.Rejection(status, code)
    }

    @Test
    fun a_deleted_login_is_gone_and_the_session_stays() = runBlocking<Unit> {
        val sut = signedIn()
        assertEquals(LoginState.Exists, sut.loginState(UID))
        deletedElsewhere()

        assertEquals(LoginState.Gone, sut.loginState(UID))
        server.forgetIdTokens()
        assertEquals(LoginState.Gone, sut.loginState(UID))

        assertEquals(listOf("lookup", "lookup", "lookup", "token"), server.methods)
        assertIs<AccountSession.SignedIn>(sut.session.value)
    }

    @Test
    fun a_stale_token_is_renewed_and_the_new_one_kept() = runBlocking<Unit> {
        val sut = signedIn()
        server.forgetIdTokens()

        assertEquals(LoginState.Exists, sut.loginState(UID))
        assertEquals(LoginState.Exists, sut.loginState(UID))

        assertEquals(listOf("lookup", "token", "lookup", "lookup"), server.methods)
    }

    @Test
    fun only_no_such_user_from_a_clear_answer_is_proof() = runBlocking<Unit> {
        val sut = signedIn()
        listOf("TOKEN_EXPIRED", "INVALID_REFRESH_TOKEN", "USER_DISABLED").forEach { code ->
            server.forgetIdTokens()
            rejecting("token", code)
            assertEquals(LoginState.Unclear, sut.loginState(UID), code)
        }
        rejecting("lookup", "USER_NOT_FOUND", status = 500)
        assertEquals(LoginState.Unclear, sut.loginState(UID))
        rejecting("lookup", "USER_NOT_FOUND", status = 429)
        assertEquals(LoginState.Unclear, sut.loginState(UID))
        server.isOffline = true
        assertEquals(LoginState.Unclear, sut.loginState(UID))

        assertIs<AccountSession.SignedIn>(sut.session.value)
    }

    @Test
    fun nothing_is_sent_about_another_account_or_without_one() = runBlocking<Unit> {
        val sut = signedIn()
        assertEquals(LoginState.Unclear, sut.loginState("uid-1"))
        sut.signOut()
        assertEquals(LoginState.Unclear, sut.loginState(UID))
        assertTrue(server.requests.isEmpty())
    }

    @Test
    fun a_renewal_that_ends_the_session_keeps_the_proof_until_the_next_sign_in() = runBlocking<Unit> {
        val sut = signedIn()
        deletedElsewhere()
        assertTrue(sut.idToken(forceRefresh = true).isLeft())

        assertIs<AccountSession.SignInExpired>(sut.session.value)
        assertEquals(LoginState.Gone, sut.loginState(UID))
        assertEquals(LoginState.Unclear, sut.loginState("uid-1"))

        server.users += FakeAuthServer.User(UID, EMAIL, FakeAuthServer.PASSWORD)
        assertTrue(sut.signIn(EMAIL, FakeAuthServer.PASSWORD).isRight())
        rejecting("token", "TOKEN_EXPIRED")
        sut.idToken(forceRefresh = true)
        assertEquals(LoginState.Unclear, sut.loginState(UID))
    }

    /** The renewal can have a vaguer code than the answer that led to it. */
    @Test
    fun what_was_said_about_the_id_token_counts_unless_the_account_is_only_disabled() = runBlocking<Unit> {
        mapOf("INVALID_REFRESH_TOKEN" to LoginState.Gone, "USER_DISABLED" to LoginState.Unclear).forEach { (code, expected) ->
            server.rejections.clear()
            val sut = signedIn()
            rejecting("lookup", "USER_NOT_FOUND")
            rejecting("token", code)

            assertTrue(sut.reload().isLeft())

            assertIs<AccountSession.SignInExpired>(sut.session.value)
            assertEquals(expected, sut.loginState(UID), code)
        }
    }

    @Test
    fun a_revoked_sign_in_is_never_gone() = runBlocking<Unit> {
        val sut = signedIn()
        rejecting("token", "INVALID_REFRESH_TOKEN")
        assertTrue(sut.idToken(forceRefresh = true).isLeft())

        assertIs<AccountSession.SignInExpired>(sut.session.value)
        assertEquals(LoginState.Unclear, sut.loginState(UID))
    }
}
