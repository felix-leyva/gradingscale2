package de.felixlf.gradingscale2.account

import arrow.core.Either
import arrow.core.left
import arrow.core.right
import de.felixlf.gradingscale2.entities.models.account.Account
import de.felixlf.gradingscale2.entities.models.account.AccountError
import de.felixlf.gradingscale2.entities.models.account.AccountProvider
import de.felixlf.gradingscale2.entities.models.account.AccountSession
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class SdkAccountServiceTest {
    private val gateway = FakeAccountGateway().apply {
        register(OTHER, "other-password", uid = "uid-other")
        register(MAIL, PASSWORD, uid = "uid-1")
    }
    private val marker = FakeSignedInAccountDao()
    private val teacher = Account("uid-1", MAIL, AccountProvider.Password, isEmailConfirmed = false)

    private fun TestScope.scopeForService() = CoroutineScope(
        backgroundScope.coroutineContext + Job() + UnconfinedTestDispatcher(testScheduler),
    )

    private fun TestScope.service(sdk: FakeAccountGateway = gateway, scope: CoroutineScope = scopeForService()) =
        SdkAccountService(sdk, marker, scope)

    private suspend fun TestScope.signedIn(scope: CoroutineScope = scopeForService()) =
        service(scope = scope).also { it.signIn(MAIL, PASSWORD).assertRight() }

    private fun <T> Either<AccountError, T>.assertRight(): T = fold({ error("Expected Right, was $it") }, { it })

    private fun <T> Either<AccountError, T>.error(): AccountError = fold({ it }, { error("Expected Left, was $it") })

    @Test
    fun wrong_password_and_unknown_address_look_alike() = runTest {
        val sut = service()

        assertEquals(AccountError.WrongCredentials, sut.signIn(MAIL, "other-password").error())
        assertEquals(AccountError.WrongCredentials, sut.signIn("nobody@school.org", PASSWORD).error())
        listOf("invalid-credential", "wrong-password", "user-not-found").forEach { code ->
            gateway.failure = code
            assertEquals(AccountError.WrongCredentials, sut.signIn(MAIL, PASSWORD).error(), code)
        }

        assertEquals(AccountSession.SignedOut, sut.session.value)
        assertNull(marker.account)
    }

    @Test
    fun no_network_changes_nothing() = runTest {
        val sut = signedIn()
        val session = sut.session.value
        gateway.isOffline = true

        val answers = listOf(
            sut.createAccount("new@school.org", PASSWORD),
            sut.signIn(OTHER, "other-password"),
            sut.sendConfirmationEmail(),
            sut.reload(),
            sut.idToken(forceRefresh = true),
            sut.sendPasswordReset(MAIL),
        )

        assertEquals(List(answers.size) { AccountError.Offline }, answers.map { it.error() })
        assertEquals(session, sut.session.value)
        assertEquals(teacher, marker.account)
        sut.signOut().assertRight()
        assertEquals(AccountSession.SignedOut, sut.session.value)
        assertNull(marker.account)
    }

    @Test
    fun expired_token_expires_and_stays_expired() = runTest {
        val endingCodes = listOf(
            "user-token-expired",
            "user-disabled",
            "user-not-found",
            "invalid-refresh-token",
            "invalid-user-token",
            "token-expired",
        )
        val signedInCalls = listOf<suspend SdkAccountService.() -> Either<AccountError, Any>>(
            { idToken(forceRefresh = true) },
            { reload() },
            { sendConfirmationEmail() },
        )
        listOf(false, true).forEach { dropsUser ->
            endingCodes.forEach { code ->
                signedInCalls.forEach { call ->
                    val case = "$code, SDK drops the user: $dropsUser"
                    val scope = scopeForService()
                    gateway.failure = null
                    val sut = signedIn(scope)
                    gateway.dropsUserOnFailure = dropsUser
                    gateway.failure = code

                    assertEquals(AccountError.SessionExpired, sut.call().error(), case)

                    assertEquals(AccountSession.SignInExpired(teacher), sut.session.value, case)
                    assertNull(gateway.currentUser, case)
                    assertEquals(AccountError.SessionExpired, sut.idToken().error(), case)
                    scope.cancel()
                    assertEquals(AccountSession.SignInExpired(teacher), service().session.value, case)
                }
            }
        }
    }

    @Test
    fun passing_errors_keep_the_session() = runTest {
        val sut = signedIn()

        gateway.failure = "too-many-requests"
        assertEquals(AccountError.TooManyAttempts, sut.idToken(forceRefresh = true).error())
        gateway.failure = "internal-error"
        assertEquals(AccountError.Unexpected("internal-error"), sut.reload().error())
        gateway.failure = "user-not-found"
        assertEquals(AccountError.WrongCredentials, sut.signIn(OTHER, "other-password").error())

        assertEquals(AccountSession.SignedIn(teacher, survivesRestart = true), sut.session.value)
        assertEquals("uid-1", gateway.currentUser?.uid)
    }

    @Test
    fun silent_sdk_sign_out_is_expired() = runTest {
        val scope = scopeForService()
        val sut = signedIn(scope)

        gateway.dropUser()

        assertEquals(AccountSession.SignInExpired(teacher), sut.session.value)
        assertEquals(AccountError.SessionExpired, sut.idToken().error())
        scope.cancel()
        assertEquals(AccountSession.SignInExpired(teacher), service().session.value)
        marker.setSignedInAccount(null)
        val fresh = service()
        assertEquals(AccountSession.SignedOut, fresh.session.value)
        assertEquals(AccountError.NotSignedIn, fresh.idToken().error())
    }

    @Test
    fun restoring_until_first_change() = runTest {
        val sdk = FakeAccountGateway(restoresAtOnce = false).apply {
            register(MAIL, PASSWORD, uid = "uid-1")
            switchUser(MAIL)
        }
        val slow = FakeAccountGateway(restoresAtOnce = false)
        val sut = service(slow)
        val token = async { sut.idToken() }
        runCurrent()

        assertEquals(AccountSession.Restoring, sut.session.value)
        assertFalse(token.isCompleted)

        slow.restore()
        assertEquals(AccountError.NotSignedIn, token.await().error())
        assertEquals(AccountSession.SignedOut, sut.session.value)
        assertEquals(AccountSession.SignedIn(teacher, survivesRestart = true), service(sdk).session.value)
    }

    @Test
    fun create_confirm_reset_sign_out() = runTest {
        val sut = service()
        val address = "new@school.org"

        assertEquals(AccountError.InvalidEmail, sut.createAccount("  ", PASSWORD).error())
        assertEquals(AccountError.WeakPassword, sut.createAccount(address, "").error())
        assertEquals(AccountError.InvalidEmail, sut.signIn("", PASSWORD).error())
        assertEquals(AccountError.WrongCredentials, sut.signIn(address, "").error())
        assertEquals(AccountError.InvalidEmail, sut.sendPasswordReset(" ").error())
        assertEquals(emptyList(), gateway.calls)

        val created = sut.createAccount("  $address ", PASSWORD).assertRight()
        assertEquals(Account("uid-$address", address, AccountProvider.Password, isEmailConfirmed = false), created)
        assertEquals(created, marker.account)
        assertEquals(AccountError.EmailInUse, sut.createAccount(address, PASSWORD).error())
        sut.sendConfirmationEmail().assertRight()

        assertFalse(sut.reload().assertRight().isEmailConfirmed)
        gateway.openConfirmationLink(address)
        gateway.calls.clear()
        val confirmed = sut.reload().assertRight()
        assertTrue(confirmed.isEmailConfirmed)
        assertEquals(listOf("reload", "token true"), gateway.calls)
        assertEquals(AccountSession.SignedIn(confirmed, survivesRestart = true), sut.session.value)
        assertEquals(confirmed, marker.account)

        assertEquals(Unit.right(), sut.sendPasswordReset("nobody@school.org"))
        sut.signIn(MAIL, PASSWORD).assertRight()
        assertEquals("uid-1", sut.idToken().assertRight().uid)
        assertEquals(AccountError.WrongCredentials, sut.signIn(OTHER, PASSWORD).error())
        assertEquals(teacher, marker.account)

        sut.signOut().assertRight()
        assertEquals(AccountSession.SignedOut, sut.session.value)
        assertNull(marker.account)
        assertEquals(AccountError.NotSignedIn, sut.idToken().error())
    }

    @Test
    fun an_unchanged_account_is_not_written_again() = runTest {
        val sut = signedIn()
        val writes = marker.writes

        gateway.restore()
        sut.reload().assertRight()

        assertEquals(writes, marker.writes)
    }

    @Test
    fun sign_in_finishing_after_sign_out_is_undone() = runTest {
        val scope = scopeForService()
        val sut = service(scope = scope)
        val gate = CompletableDeferred<Unit>().also { gateway.gate = it }
        val signIn = async { sut.signIn(MAIL, PASSWORD) }
        runCurrent()

        sut.signOut().assertRight()
        gate.complete(Unit)

        assertEquals(AccountError.NotSignedIn.left(), signIn.await())
        assertEquals(AccountSession.SignedOut, sut.session.value)
        assertNull(marker.account)
        assertNull(gateway.currentUser)
        scope.cancel()
        assertEquals(AccountSession.SignedOut, service().session.value)
    }

    @Test
    fun sign_in_abandoned_before_sign_out_is_undone() = runTest {
        val sut = service()
        val gate = CompletableDeferred<Unit>().also { gateway.gate = it }
        val signIn = launch { sut.signIn(MAIL, PASSWORD) }
        runCurrent()

        signIn.cancel()
        runCurrent()
        sut.signOut().assertRight()
        gate.complete(Unit)
        signIn.join()

        assertEquals(AccountSession.SignedOut, sut.session.value)
        assertNull(marker.account)
        assertNull(gateway.currentUser)
    }

    @Test
    fun sign_out_also_reaches_a_queued_sign_in() = runTest {
        val sut = signedIn()
        val gate = CompletableDeferred<Unit>().also { gateway.gate = it }
        val token = async { sut.idToken(forceRefresh = true) }
        runCurrent()
        val queued = async { sut.signIn(OTHER, "other-password") }
        runCurrent()

        sut.signOut().assertRight()
        gate.complete(Unit)

        assertEquals(AccountError.NotSignedIn.left(), token.await())
        assertEquals(AccountError.NotSignedIn.left(), queued.await())
        assertEquals(AccountSession.SignedOut, sut.session.value)
        assertNull(marker.account)
        assertNull(gateway.currentUser)
    }

    @Test
    fun late_failure_of_one_account_does_not_end_the_next() = runTest {
        val sut = signedIn()
        val gate = CompletableDeferred<Unit>().also { gateway.gate = it }
        gateway.failure = "user-disabled"
        val token = async { sut.idToken(forceRefresh = true) }
        runCurrent()

        sut.signOut().assertRight()
        val next = async { sut.signIn(OTHER, "other-password") }
        runCurrent()
        gateway.failure = null
        gate.complete(Unit)

        assertEquals(AccountError.NotSignedIn.left(), token.await())
        assertEquals("uid-other", next.await().assertRight().uid)
        assertEquals("uid-other", marker.account?.uid)
        assertEquals("uid-other", gateway.currentUser?.uid)
    }

    @Test
    fun failure_for_a_user_who_is_gone_leaves_the_new_one() = runTest {
        val sut = signedIn()
        val gate = CompletableDeferred<Unit>().also { gateway.gate = it }
        gateway.failure = "user-token-expired"
        val token = async { sut.idToken(forceRefresh = true) }
        runCurrent()

        gateway.switchUser(OTHER)
        gate.complete(Unit)

        assertEquals(AccountError.NotSignedIn.left(), token.await())
        assertEquals("uid-other", gateway.currentUser?.uid)
        assertEquals("uid-other", marker.account?.uid)
    }

    @Test
    fun token_of_a_replaced_user_is_dropped() = runTest {
        val sut = signedIn()
        val gate = CompletableDeferred<Unit>().also { gateway.gate = it }
        val token = async { sut.idToken() }
        runCurrent()

        gateway.switchUser(OTHER)
        gate.complete(Unit)

        assertEquals(AccountError.NotSignedIn, token.await().error())
    }

    @Test
    fun sign_out_and_failed_sign_in_while_restoring() = runTest {
        val sdk = FakeAccountGateway(restoresAtOnce = false)
        marker.setSignedInAccount(teacher)
        val sut = service(sdk)
        val signIn = async { sut.signIn(MAIL, PASSWORD) }
        val signOut = async { sut.signOut() }
        runCurrent()
        assertEquals(AccountSession.Restoring, sut.session.value)
        assertEquals(teacher, marker.account)

        sdk.restore()

        assertEquals(AccountError.WrongCredentials, signIn.await().error())
        signOut.await().assertRight()
        assertEquals(AccountSession.SignedOut, sut.session.value)
        assertNull(marker.account)
    }

    @Test
    fun sign_out_fails_safely() = runTest {
        val sut = signedIn()
        val session = sut.session.value

        marker.failsToWrite = true
        assertEquals(AccountError.Unexpected("account_marker"), sut.signOut().error())
        assertEquals("uid-1", gateway.currentUser?.uid)
        assertEquals(session, sut.session.value)

        marker.failsToWrite = false
        gateway.failsToSignOut = true
        assertEquals(AccountError.Unexpected("sign_out"), sut.signOut().error())
        assertEquals(session, sut.session.value)
        assertEquals(teacher, marker.account)

        gateway.dropUser()
        assertEquals(AccountError.Unexpected("sign_out"), sut.signOut().error())
        assertEquals(AccountSession.SignInExpired(teacher), sut.session.value)
        assertEquals(teacher, marker.account)
    }

    private companion object {
        const val MAIL = "teacher@school.org"
        const val OTHER = "other@school.org"
        const val PASSWORD = "secret-password"
    }
}
