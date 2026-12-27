package de.felixlf.gradingscale2.account

import arrow.core.left
import arrow.core.right
import de.felixlf.gradingscale2.FakeSecretStore
import de.felixlf.gradingscale2.RecordingAntilog
import de.felixlf.gradingscale2.entities.models.account.Account
import de.felixlf.gradingscale2.entities.models.account.AccountError
import de.felixlf.gradingscale2.entities.models.account.AccountProvider
import de.felixlf.gradingscale2.entities.models.account.AccountSession
import de.felixlf.gradingscale2.entities.models.account.ConfirmSignInError
import de.felixlf.gradingscale2.entities.models.account.DeleteAccountError
import de.felixlf.gradingscale2.entities.models.account.SignInProof
import de.felixlf.gradingscale2.secrets.EncryptedFileSecretStore
import de.felixlf.gradingscale2.secrets.FakeKeyProtector
import de.felixlf.gradingscale2.secrets.SecretStoreError
import io.github.aakira.napier.Napier
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlin.io.path.createTempDirectory
import kotlin.io.path.exists
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

@Suppress("ktlint:standard:function-naming")
class RestAccountDeletionTest {
    private val folder = createTempDirectory("account-deletion")
    private val accountFile = folder.resolve("account.bin")
    private val keyProtector = FakeKeyProtector()
    private val server = FakeAuthServer().apply { addUser(COLLEAGUE) }
    private val teacher = Account("uid-2", TEACHER, AccountProvider.Password, isEmailConfirmed = false)
    private val signedIn = AccountSession.SignedIn(teacher, survivesRestart = true)
    private val rightPassword = SignInProof.Password(FakeAuthServer.PASSWORD)

    @AfterTest
    fun tearDown() {
        folder.toFile().deleteRecursively()
    }

    private fun createSUT() = testAccountService(server, EncryptedFileSecretStore(accountFile, listOf(keyProtector)))

    private suspend fun signedIn(): RestAccountService {
        server.rejections.clear()
        if (server.users.none { it.email == TEACHER }) server.addTeacher()
        return createSUT().also { assertTrue(it.signIn(TEACHER, FakeAuthServer.PASSWORD).isRight()) }.also { server.requests.clear() }
    }

    private fun FakeAuthServer.addTeacher() = users.add(FakeAuthServer.User("uid-2", TEACHER, FakeAuthServer.PASSWORD))

    private fun rejection(code: String, status: Int = 400) = FakeAuthServer.Rejection(status, code)

    private fun confirmFailed(error: AccountError) = ConfirmSignInError.Failed(error).left()

    @Test
    fun password_confirms_the_account_and_a_wrong_one_does_not() = runBlocking<Unit> {
        val sut = signedIn()
        val wrong = confirmFailed(AccountError.WrongCredentials)

        assertEquals(wrong, sut.confirmSignIn(SignInProof.Password("")))
        assertTrue(server.requests.isEmpty())
        assertEquals(wrong, sut.confirmSignIn(SignInProof.Password("wrong")))
        val before = sut.idToken().getOrNull()?.value
        assertEquals(Unit.right(), sut.confirmSignIn(rightPassword))

        assertEquals(listOf("signInWithPassword", "token", "signInWithPassword"), server.methods)
        val after = sut.idToken().getOrNull()?.value
        assertFalse(before == after, "A deletion needs the token of the new sign-in")
        assertEquals(signedIn, sut.session.value)

        val restarted = createSUT()
        restarted.idToken()
        val issuedLast = server.fieldsOf(server.requests.last()).getValue("refresh_token")
        assertEquals("refresh-token-${after.orEmpty().substringAfterLast('-').toInt() + 1}", issuedLast)
    }

    /** Not built on desktop yet, although a Google account can exist here. */
    @Test
    fun google_cannot_confirm() = runBlocking<Unit> {
        val sut = signedIn()

        assertEquals(confirmFailed(AccountError.Unexpected("confirm-unavailable")), sut.confirmSignIn(SignInProof.Google))

        assertTrue(server.requests.isEmpty())
        assertEquals(signedIn, sut.session.value)
    }

    @Test
    fun another_account_behind_the_address_is_refused() = runBlocking<Unit> {
        val sut = signedIn()
        val token = sut.idToken().getOrNull()?.value
        server.users.removeAll { it.email == TEACHER }
        server.users.add(FakeAuthServer.User("uid-new", TEACHER, FakeAuthServer.PASSWORD))

        assertEquals(ConfirmSignInError.OtherAccount.left(), sut.confirmSignIn(rightPassword))

        assertEquals(signedIn, sut.session.value)
        assertEquals(token, sut.idToken().getOrNull()?.value)
    }

    @Test
    fun failed_confirmations_change_nothing() = runBlocking<Unit> {
        val sut = signedIn()
        listOf(
            rejection("TOO_MANY_ATTEMPTS_TRY_LATER") to AccountError.TooManyAttempts,
            rejection("USER_DISABLED", status = 500) to AccountError.Unexpected("HTTP_500"),
            // The address is unknown, but the server still takes the refresh token: not expired
            rejection("EMAIL_NOT_FOUND") to AccountError.WrongCredentials,
        ).forEach { (rejection, error) ->
            server.rejections["signInWithPassword"] = rejection
            assertEquals(confirmFailed(error), sut.confirmSignIn(rightPassword), rejection.message)
        }
        server.isOffline = true
        assertEquals(confirmFailed(AccountError.Offline), sut.confirmSignIn(rightPassword))

        assertEquals(signedIn, sut.session.value)
        assertEquals(signedIn, createSUT().session.value)
    }

    @Test
    fun confirming_an_account_that_is_gone_or_disabled_expires_it() = runBlocking<Unit> {
        listOf("EMAIL_NOT_FOUND" to "USER_NOT_FOUND", "USER_DISABLED" to "USER_DISABLED").forEach { (answer, renewal) ->
            val sut = signedIn()
            server.rejections["signInWithPassword"] = rejection(answer)
            server.rejections["token"] = rejection(renewal)

            assertEquals(confirmFailed(AccountError.SessionExpired), sut.confirmSignIn(rightPassword), answer)

            assertEquals(AccountSession.SignInExpired(teacher), sut.session.value, answer)
            assertEquals(confirmFailed(AccountError.SessionExpired), sut.confirmSignIn(rightPassword), answer)
        }
    }

    /** With email enumeration protection the server answers as for a wrong password. */
    @Test
    fun confirming_an_account_deleted_elsewhere_expires_it() = runBlocking<Unit> {
        val sut = signedIn()
        server.users.removeAll { it.email == TEACHER }

        assertEquals(confirmFailed(AccountError.SessionExpired), sut.confirmSignIn(rightPassword))

        assertEquals(listOf("signInWithPassword", "token"), server.methods)
        assertEquals(AccountSession.SignInExpired(teacher), sut.session.value)
    }

    @Test
    fun a_failed_token_renewal_is_the_answer_to_an_unclear_confirmation() = runBlocking<Unit> {
        val sut = signedIn()
        server.rejections["token"] = rejection("UNAVAILABLE", status = 503)
        listOf("EMAIL_NOT_FOUND", "USER_DISABLED", "INVALID_LOGIN_CREDENTIALS").forEach { code ->
            server.rejections["signInWithPassword"] = rejection(code)
            assertEquals(confirmFailed(AccountError.Unexpected("HTTP_503")), sut.confirmSignIn(rightPassword), code)
        }
        assertEquals(signedIn, sut.session.value)
    }

    @Test
    fun a_deleted_account_is_signed_out_for_good() = runBlocking<Unit> {
        val sut = signedIn()

        assertEquals(Unit.right(), sut.deleteAccount("uid-2"))

        assertEquals(listOf(COLLEAGUE), server.users.map { it.email })
        assertEquals(listOf("delete"), server.methods)
        assertEquals(AccountSession.SignedOut, sut.session.value)
        assertFalse(accountFile.exists())
        assertEquals(AccountSession.SignedOut, createSUT().session.value)
        assertEquals(DeleteAccountError.Refused(AccountError.NotSignedIn).left(), sut.deleteAccount("uid-2"))
        assertEquals(1, server.requests.size)
    }

    @Test
    fun a_user_the_server_does_not_know_is_gone_without_a_renewal() = runBlocking<Unit> {
        val sut = signedIn()
        server.users.removeAll { it.email == TEACHER }

        assertEquals(Unit.right(), sut.deleteAccount("uid-2"))

        assertEquals(listOf("delete"), server.methods)
        assertEquals(AccountSession.SignedOut, sut.session.value)
        assertFalse(accountFile.exists())
    }

    @Test
    fun a_stale_or_missing_id_token_is_renewed_once() = runBlocking<Unit> {
        listOf("INVALID_ID_TOKEN", "TOKEN_EXPIRED").forEach { code ->
            val sut = signedIn()
            server.rejections["delete"] = rejection(code)
            assertEquals(DeleteAccountError.Unclear(AccountError.Unexpected(code)).left(), sut.deleteAccount("uid-2"), code)
            assertEquals(listOf("delete", "token", "delete"), server.methods, code)
            assertEquals(signedIn, sut.session.value, code)
        }
        val sut = signedIn()
        server.forgetIdTokens()
        assertEquals(Unit.right(), sut.deleteAccount("uid-2"))
        assertEquals(listOf("delete", "token", "delete"), server.methods)

        signedIn()
        val restarted = createSUT()
        assertEquals(Unit.right(), restarted.deleteAccount("uid-2"))
        assertEquals(listOf("token", "delete"), server.methods)
        assertEquals(listOf(COLLEAGUE), server.users.map { it.email })
    }

    @Test
    fun a_renewal_for_an_unknown_user_means_gone() = runBlocking<Unit> {
        val sut = signedIn()
        server.forgetIdTokens()
        server.users.removeAll { it.email == TEACHER }

        assertEquals(Unit.right(), sut.deleteAccount("uid-2"))

        assertEquals(listOf("delete", "token"), server.methods)
        assertEquals(AccountSession.SignedOut, sut.session.value)
        assertFalse(accountFile.exists())
    }

    /** A password changed on another device revokes the sign-in; the account lives on and must not be reported deleted. */
    @Test
    fun a_revoked_or_disabled_sign_in_is_expired_and_not_a_deleted_account() = runBlocking<Unit> {
        val revoked = DeleteAccountError.Unclear(AccountError.SessionExpired)
        mapOf(
            "TOKEN_EXPIRED" to revoked,
            "INVALID_REFRESH_TOKEN" to revoked,
            "USER_DISABLED" to DeleteAccountError.Refused(AccountError.UserDisabled),
        ).forEach { (code, error) ->
            val sut = signedIn()
            server.rejections["delete"] = rejection("TOKEN_EXPIRED")
            server.rejections["token"] = rejection(code)

            assertEquals(error.left(), sut.deleteAccount("uid-2"), code)

            assertEquals(listOf("delete", "token"), server.methods, code)
            assertEquals(2, server.users.size, code)
            assertEquals(AccountSession.SignInExpired(teacher), sut.session.value, code)
            assertEquals(AccountSession.SignInExpired(teacher), createSUT().session.value, code)
        }
    }

    @Test
    fun a_renewal_without_a_clear_answer_keeps_the_sign_in() = runBlocking<Unit> {
        val sut = signedIn()
        server.forgetIdTokens()
        server.rejections["token"] = rejection("TOKEN_EXPIRED", status = 503)

        assertEquals(DeleteAccountError.Unclear(AccountError.Unexpected("HTTP_503")).left(), sut.deleteAccount("uid-2"))

        assertEquals(signedIn, sut.session.value)
    }

    @Test
    fun an_account_that_may_still_exist_stays_signed_in() = runBlocking<Unit> {
        val sut = signedIn()
        listOf(
            rejection("CREDENTIAL_TOO_OLD_LOGIN_AGAIN") to DeleteAccountError.NeedsFreshSignIn,
            rejection("USER_DISABLED") to DeleteAccountError.Refused(AccountError.UserDisabled),
            rejection("USER_NOT_FOUND", status = 429) to DeleteAccountError.Refused(AccountError.TooManyAttempts),
            rejection("USER_NOT_FOUND", status = 500) to DeleteAccountError.Unclear(AccountError.Unexpected("HTTP_500")),
            rejection("OPERATION_NOT_ALLOWED") to DeleteAccountError.Unclear(AccountError.Unexpected("OPERATION_NOT_ALLOWED")),
        ).forEach { (rejection, error) ->
            server.rejections["delete"] = rejection
            assertEquals(error.left(), sut.deleteAccount("uid-2"), "${rejection.status} ${rejection.message}")
        }
        server.rejections.clear()
        server.isGarbled = true
        assertTrue(sut.deleteAccount("uid-2").leftOrNull() is DeleteAccountError.Unclear)
        server.isGarbled = false
        server.isOffline = true
        assertEquals(DeleteAccountError.Unclear(AccountError.Offline).left(), sut.deleteAccount("uid-2"))
        server.isOffline = false
        assertEquals(DeleteAccountError.Refused(AccountError.NotSignedIn).left(), sut.deleteAccount("uid-1"))

        assertEquals(signedIn, sut.session.value)
        assertEquals(signedIn, createSUT().session.value)
        assertEquals(2, server.users.size)
    }

    @Test
    fun an_expired_sign_in_deletes_nothing() = runBlocking<Unit> {
        val sut = signedIn()
        server.rejections["token"] = rejection("TOKEN_EXPIRED")
        sut.idToken(forceRefresh = true)
        server.requests.clear()

        assertEquals(DeleteAccountError.Refused(AccountError.SessionExpired).left(), sut.deleteAccount("uid-2"))

        assertTrue(server.requests.isEmpty())
        assertEquals(AccountSession.SignInExpired(teacher), sut.session.value)
    }

    @Test
    fun an_account_file_which_cannot_be_erased_is_no_error() = runBlocking<Unit> {
        server.addTeacher()
        val store = FakeSecretStore()
        val sut = testAccountService(server, store)
        sut.signIn(TEACHER, FakeAuthServer.PASSWORD)
        store.eraseFailure = SecretStoreError.WriteFailed(IllegalStateException())

        assertEquals(Unit.right(), sut.deleteAccount("uid-2"))

        assertEquals(AccountSession.SignedOut, sut.session.value)
        assertEquals(AccountError.NotSignedIn.left(), sut.idToken())
    }

    @Test
    fun sign_out_or_leaving_during_the_deletion_does_not_stop_it() = runBlocking<Unit> {
        withTimeout(10.seconds) {
            val sut = signedIn()
            val hold = FakeAuthServer.Hold().also { server.holds["delete"] = it }
            val deletion = async { sut.deleteAccount("uid-2") }
            hold.arrived.await()
            assertEquals(Unit.right(), sut.signOut())
            hold.release.complete(Unit)
            assertEquals(Unit.right(), deletion.await())
            assertEquals(AccountSession.SignedOut, sut.session.value)

            val next = signedIn()
            val secondHold = FakeAuthServer.Hold().also { server.holds["delete"] = it }
            val abandoned = launch { next.deleteAccount("uid-2") }
            secondHold.arrived.await()
            abandoned.cancel()
            secondHold.release.complete(Unit)
            abandoned.join()
            assertEquals(AccountSession.SignedOut, next.session.value)
            assertEquals(listOf(COLLEAGUE), server.users.map { it.email })
        }
    }

    @Test
    fun a_sign_out_during_the_renewal_or_before_its_turn_sends_no_deletion() = runBlocking<Unit> {
        withTimeout(10.seconds) {
            val sut = signedIn()
            server.forgetIdTokens()
            val hold = FakeAuthServer.Hold().also { server.holds["token"] = it }
            val deletion = async { sut.deleteAccount("uid-2") }
            hold.arrived.await()
            val queued = async(start = CoroutineStart.UNDISPATCHED) { sut.deleteAccount("uid-2") }
            sut.signOut()
            hold.release.complete(Unit)

            val refused = DeleteAccountError.Refused(AccountError.NotSignedIn).left()
            assertEquals(refused, deletion.await())
            assertEquals(refused, queued.await())
            assertEquals(listOf("delete", "token"), server.methods)
            assertEquals(2, server.users.size)
        }
    }

    @Test
    fun the_password_is_neither_logged_nor_stored() = runBlocking<Unit> {
        val logs = RecordingAntilog().also(Napier::base)
        try {
            val sut = signedIn()
            sut.confirmSignIn(rightPassword)
            server.isOffline = true
            sut.confirmSignIn(rightPassword)
            sut.deleteAccount("uid-2")
        } finally {
            Napier.takeLogarithm(logs)
        }
        assertEquals(emptyList(), logs.lines)
        assertFalse(FakeAuthServer.PASSWORD in accountFile.toFile().readText(Charsets.ISO_8859_1))
        assertFalse(FakeAuthServer.PASSWORD in rightPassword.toString())
    }

    private companion object {
        const val TEACHER = "teacher@school.test"
        const val COLLEAGUE = "colleague@school.test"
    }
}
