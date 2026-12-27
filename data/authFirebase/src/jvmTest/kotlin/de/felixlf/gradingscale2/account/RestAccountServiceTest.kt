package de.felixlf.gradingscale2.account

import arrow.core.left
import arrow.core.right
import de.felixlf.gradingscale2.FakeSecretStore
import de.felixlf.gradingscale2.entities.models.account.Account
import de.felixlf.gradingscale2.entities.models.account.AccountError
import de.felixlf.gradingscale2.entities.models.account.AccountProvider
import de.felixlf.gradingscale2.entities.models.account.AccountSession
import de.felixlf.gradingscale2.entities.models.account.ProviderSignInError
import de.felixlf.gradingscale2.secrets.EncryptedFileSecretStore
import de.felixlf.gradingscale2.secrets.FakeKeyProtector
import de.felixlf.gradingscale2.secrets.SecretStoreError
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlin.io.path.createTempDirectory
import kotlin.io.path.deleteExisting
import kotlin.io.path.exists
import kotlin.io.path.readBytes
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

@Suppress("ktlint:standard:function-naming")
class RestAccountServiceTest {
    private val folder = createTempDirectory("account")
    private val accountFile = folder.resolve("account.bin")
    private val keyProtector = FakeKeyProtector()
    private val server = FakeAuthServer()
    private val clock = FakeClock()

    @AfterTest
    fun tearDown() {
        folder.toFile().deleteRecursively()
    }

    private fun createSUT() =
        testAccountService(server, EncryptedFileSecretStore(accountFile, listOf(keyProtector)), clock)

    private suspend fun signedIn(email: String = TEACHER): RestAccountService {
        if (server.users.none { it.email == email }) server.addUser(email)
        return createSUT().also { assertTrue(it.signIn(email, FakeAuthServer.PASSWORD).isRight()) }
    }

    private suspend fun RestAccountService.tokenValue(forceRefresh: Boolean = false): String? =
        idToken(forceRefresh).getOrNull()?.value

    private fun account(uid: String = "uid-1", email: String = TEACHER, isEmailConfirmed: Boolean = false) =
        Account(uid, email, AccountProvider.Password, isEmailConfirmed)

    /** The defaults of the port: desktop has no Google sign-in yet (#105). */
    @Test
    fun google_is_not_available() = runBlocking<Unit> {
        val sut = createSUT()

        assertFalse(sut.canSignInWithGoogle)
        assertEquals(ProviderSignInError.Failed(AccountError.Unexpected("google-unavailable")).left(), sut.signInWithGoogle())
        assertEquals(AccountSession.SignedOut, sut.session.value)
    }

    @Test
    fun wrong_password_and_unknown_address_look_alike() = runBlocking<Unit> {
        server.addUser("colleague@school.test", "other-password")
        server.addUser(TEACHER)
        val wrong = AccountError.WrongCredentials.left()

        listOf(true, false).forEach { isProtected ->
            server.isEnumerationProtected = isProtected
            val sut = createSUT()

            assertEquals(wrong, sut.signIn(TEACHER, "other-password"))
            assertEquals(wrong, sut.signIn("nobody@school.test", FakeAuthServer.PASSWORD))
            assertEquals(AccountSession.SignedOut, sut.session.value)
            assertFalse(accountFile.exists())
        }
    }

    @Test
    fun no_network_changes_nothing() = runBlocking<Unit> {
        server.addUser(TEACHER)
        val offline = AccountError.Offline.left()
        server.isOffline = true
        val signedOut = createSUT()
        assertEquals(offline, signedOut.createAccount("new@school.test", FakeAuthServer.PASSWORD))
        assertEquals(offline, signedOut.signIn(TEACHER, FakeAuthServer.PASSWORD))
        assertEquals(offline, signedOut.sendPasswordReset(TEACHER))
        assertEquals(AccountSession.SignedOut, signedOut.session.value)
        assertFalse(accountFile.exists())

        server.isOffline = false
        val sut = signedIn()
        val session = sut.session.value
        val stored = accountFile.readBytes()
        server.isOffline = true

        assertEquals(offline, sut.idToken(forceRefresh = true))
        assertEquals(offline, sut.reload())
        assertEquals(offline, sut.sendConfirmationEmail())
        assertEquals(session, sut.session.value)
        assertContentEquals(stored, accountFile.readBytes())
        assertEquals(Unit.right(), sut.signOut())
        assertFalse(accountFile.exists())
    }

    @Test
    fun a_failing_lookup_after_the_password_leaves_the_user_signed_out() = runBlocking<Unit> {
        server.addUser(TEACHER)
        server.rejections["lookup"] = FakeAuthServer.Rejection(500, "BACKEND_ERROR")
        val sut = createSUT()

        assertEquals(AccountError.Unexpected("HTTP_500").left(), sut.signIn(TEACHER, FakeAuthServer.PASSWORD))

        assertEquals(AccountSession.SignedOut, sut.session.value)
        assertFalse(accountFile.exists())
    }

    @Test
    fun expired_token_is_refreshed_or_expires_session() = runBlocking<Unit> {
        val sut = signedIn()
        val first = sut.tokenValue()

        clock.advance(3299.seconds)
        assertEquals(first, sut.tokenValue())
        assertFalse("token" in server.methods)

        clock.advance(1.seconds)
        val second = sut.tokenValue()
        assertNotEquals(first, second)
        assertEquals(second, sut.tokenValue())
        assertEquals(1, server.methods.count { it == "token" })

        val restarted = createSUT()
        assertTrue(restarted.idToken().isRight())
        val sent = server.requests.filter { "refresh_token" in server.fieldsOf(it) }.map { server.fieldsOf(it)["refresh_token"] }
        assertNotEquals(sent.first(), sent.last(), "The rotated refresh token was not stored")
    }

    @Test
    fun rejected_refresh_token_expires_the_session_for_good() = runBlocking<Unit> {
        listOf("TOKEN_EXPIRED", "USER_DISABLED", "USER_NOT_FOUND", "INVALID_REFRESH_TOKEN").forEach { code ->
            server.rejections.clear()
            val sut = signedIn()
            server.rejections["token"] = FakeAuthServer.Rejection(400, code)

            assertEquals(AccountError.SessionExpired.left(), sut.idToken(forceRefresh = true), code)

            val expired = AccountSession.SignInExpired(account())
            assertEquals(expired, sut.session.value, code)
            val restarted = createSUT()
            assertEquals(expired, restarted.session.value, code)
            assertEquals(AccountError.SessionExpired.left(), restarted.idToken(), code)
        }
        assertFalse("signUp" in server.methods)
    }

    @Test
    fun a_failed_refresh_which_says_nothing_about_the_account_keeps_the_session() = runBlocking<Unit> {
        val sut = signedIn()
        val session = sut.session.value
        val stored = accountFile.readBytes()
        val failures = listOf(
            FakeAuthServer.Rejection(429, "TOKEN_EXPIRED") to AccountError.TooManyAttempts,
            FakeAuthServer.Rejection(500, "TOKEN_EXPIRED") to AccountError.Unexpected("HTTP_500"),
            FakeAuthServer.Rejection(400, "PROJECT_NUMBER_MISMATCH") to AccountError.Unexpected("PROJECT_NUMBER_MISMATCH"),
        )

        failures.forEach { (rejection, error) ->
            server.rejections["token"] = rejection
            assertEquals(error.left(), sut.idToken(forceRefresh = true))
            assertEquals(session, sut.session.value)
            assertContentEquals(stored, accountFile.readBytes())
        }
    }

    @Test
    fun create_confirm_reset_sign_out() = runBlocking<Unit> {
        server.addUser("colleague@school.test")
        val sut = createSUT()

        val created = sut.createAccount("  $TEACHER ", FakeAuthServer.PASSWORD)

        assertEquals(account(uid = "uid-2").right(), created)
        assertEquals(AccountSession.SignedIn(account(uid = "uid-2"), survivesRestart = true), sut.session.value)
        assertFalse("lookup" in server.methods)
        assertEquals(Unit.right(), sut.sendConfirmationEmail())
        assertEquals(listOf("VERIFY_EMAIL $TEACHER"), server.mails)

        assertEquals(account(uid = "uid-2").right(), sut.reload())
        val unconfirmedToken = sut.tokenValue()
        server.users.last().isVerified = true
        val confirmed = account(uid = "uid-2", isEmailConfirmed = true)
        assertEquals(confirmed.right(), sut.reload())
        assertEquals(listOf("lookup", "token"), server.methods.takeLast(2))
        assertNotEquals(unconfirmedToken, sut.tokenValue())
        assertEquals(AccountSession.SignedIn(confirmed, survivesRestart = true), createSUT().session.value)

        listOf(true, false).forEach { isProtected ->
            server.isEnumerationProtected = isProtected
            assertEquals(Unit.right(), sut.sendPasswordReset(" $TEACHER "))
            assertEquals(Unit.right(), sut.sendPasswordReset("nobody@school.test"))
        }
        assertEquals(2, server.mails.count { it == "PASSWORD_RESET $TEACHER" })

        assertEquals(Unit.right(), sut.signOut())
        assertEquals(AccountSession.SignedOut, sut.session.value)
        assertFalse(accountFile.exists())
    }

    @Test
    fun refused_account_creation_says_why() = runBlocking<Unit> {
        server.addUser(TEACHER)
        val sut = createSUT()

        assertEquals(AccountError.EmailInUse.left(), sut.createAccount(TEACHER, FakeAuthServer.PASSWORD))
        server.rejections["signUp"] = FakeAuthServer.Rejection(400, "WEAK_PASSWORD : Password should be at least 6 characters")
        assertEquals(AccountError.WeakPassword.left(), sut.createAccount("new@school.test", "short"))
        val requests = server.requests.size
        assertEquals(AccountError.InvalidEmail.left(), sut.createAccount("  ", FakeAuthServer.PASSWORD))
        assertEquals(AccountError.WeakPassword.left(), sut.createAccount("new@school.test", ""))
        assertEquals(requests, server.requests.size)
        assertEquals(AccountSession.SignedOut, sut.session.value)
    }

    @Test
    fun an_empty_password_is_wrong_without_asking_the_server() = runBlocking<Unit> {
        val sut = createSUT()

        assertEquals(AccountError.WrongCredentials.left(), sut.signIn(TEACHER, ""))

        assertTrue(server.requests.isEmpty())
    }

    @Test
    fun a_stale_id_token_is_renewed_once() = runBlocking<Unit> {
        val sut = signedIn()
        server.forgetIdTokens()
        val before = server.requests.size

        assertEquals(Unit.right(), sut.sendConfirmationEmail())

        assertEquals(listOf("sendOobCode", "token", "sendOobCode"), server.methods.drop(before))
        server.rejections["sendOobCode"] = FakeAuthServer.Rejection(400, "USER_NOT_FOUND")
        assertEquals(AccountError.Unexpected("USER_NOT_FOUND").left(), sut.sendConfirmationEmail())
        assertIs<AccountSession.SignedIn>(sut.session.value)
    }

    @Test
    fun signed_out_and_expired_give_no_token() = runBlocking<Unit> {
        val notSignedIn = AccountError.NotSignedIn.left()
        val signedOut = createSUT()
        assertEquals(notSignedIn, signedOut.idToken())
        assertEquals(notSignedIn, signedOut.sendConfirmationEmail())
        assertEquals(notSignedIn, signedOut.reload())
        assertTrue(server.requests.isEmpty())

        val sut = signedIn()
        server.rejections["token"] = FakeAuthServer.Rejection(400, "TOKEN_EXPIRED")
        clock.advance(3600.seconds)
        val expired = AccountError.SessionExpired.left()
        assertEquals(expired, sut.idToken())
        assertEquals(expired, sut.sendConfirmationEmail())
        assertEquals(expired, sut.reload())
    }

    @Test
    fun sign_out_does_not_wait_for_a_refresh_and_drops_its_answer() = runBlocking<Unit> {
        val sut = signedIn()
        val hold = FakeAuthServer.Hold().also { server.holds["token"] = it }

        withTimeout(10.seconds) {
            val refresh = async { sut.idToken(forceRefresh = true) }
            hold.arrived.await()
            assertEquals(Unit.right(), sut.signOut())
            hold.release.complete(Unit)

            assertEquals(AccountError.NotSignedIn.left(), refresh.await())
        }
        assertEquals(AccountSession.SignedOut, sut.session.value)
        assertFalse(accountFile.exists())
    }

    @Test
    fun sign_out_also_drops_calls_which_are_still_waiting() = runBlocking<Unit> {
        server.addUser("colleague@school.test")
        val sut = signedIn()
        val hold = FakeAuthServer.Hold().also { server.holds["token"] = it }

        withTimeout(10.seconds) {
            val refresh = async { sut.idToken(forceRefresh = true) }
            hold.arrived.await()
            // Undispatched: both are queued behind the refresh before the sign-out
            val signIn = async(start = CoroutineStart.UNDISPATCHED) { sut.signIn("colleague@school.test", FakeAuthServer.PASSWORD) }
            val create = async(start = CoroutineStart.UNDISPATCHED) { sut.createAccount("new@school.test", FakeAuthServer.PASSWORD) }
            assertEquals(Unit.right(), sut.signOut())
            hold.release.complete(Unit)

            listOf(refresh, signIn, create).forEach { assertEquals(AccountError.NotSignedIn.left(), it.await()) }
        }
        assertEquals(AccountSession.SignedOut, sut.session.value)
        assertFalse(accountFile.exists())
    }

    @Test
    fun sign_out_drops_a_running_sign_in() = runBlocking<Unit> {
        server.addUser(TEACHER)
        val sut = createSUT()
        val hold = FakeAuthServer.Hold().also { server.holds["lookup"] = it }

        withTimeout(10.seconds) {
            val signIn = async { sut.signIn(TEACHER, FakeAuthServer.PASSWORD) }
            hold.arrived.await()
            sut.signOut()
            hold.release.complete(Unit)

            assertEquals(AccountError.NotSignedIn.left(), signIn.await())
        }
        assertEquals(AccountSession.SignedOut, sut.session.value)
        assertFalse(accountFile.exists())
    }

    @Test
    fun the_next_account_never_gets_the_token_of_the_previous_one() = runBlocking<Unit> {
        server.addUser(TEACHER)
        server.addUser("colleague@school.test")
        val sut = signedIn()
        val first = sut.tokenValue()

        sut.signIn("colleague@school.test", FakeAuthServer.PASSWORD)

        val token = sut.idToken().getOrNull()
        assertEquals("uid-2", token?.uid)
        assertNotEquals(first, token?.value)
    }

    @Test
    fun a_deleted_account_file_is_not_brought_back() = runBlocking<Unit> {
        val sut = signedIn()
        accountFile.deleteExisting()

        assertTrue(sut.idToken(forceRefresh = true).isRight())

        assertFalse(accountFile.exists())
    }

    @Test
    fun an_account_file_which_cannot_be_deleted_keeps_the_session() = runBlocking<Unit> {
        server.addUser(TEACHER)
        server.addUser("colleague@school.test")
        val store = FakeSecretStore()
        val sut = testAccountService(server, store, clock)
        sut.signIn(TEACHER, FakeAuthServer.PASSWORD)
        val session = sut.session.value
        store.eraseFailure = SecretStoreError.WriteFailed(IllegalStateException())
        val failed = AccountError.Unexpected("account_file").left()

        assertEquals(failed, sut.signIn("colleague@school.test", FakeAuthServer.PASSWORD))
        assertEquals(failed, sut.createAccount("new@school.test", FakeAuthServer.PASSWORD))
        assertEquals(failed, sut.signOut())

        assertEquals(session, sut.session.value)
        assertEquals("uid-1", sut.idToken().getOrNull()?.uid)
    }

    private companion object {
        const val TEACHER = "teacher@school.test"
    }
}
