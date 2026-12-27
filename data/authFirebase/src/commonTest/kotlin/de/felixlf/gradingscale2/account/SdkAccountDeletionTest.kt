package de.felixlf.gradingscale2.account

import arrow.core.Either
import arrow.core.left
import arrow.core.right
import de.felixlf.gradingscale2.entities.models.account.Account
import de.felixlf.gradingscale2.entities.models.account.AccountError
import de.felixlf.gradingscale2.entities.models.account.AccountProvider
import de.felixlf.gradingscale2.entities.models.account.AccountSession
import de.felixlf.gradingscale2.entities.models.account.ConfirmSignInError
import de.felixlf.gradingscale2.entities.models.account.DeleteAccountError
import de.felixlf.gradingscale2.entities.models.account.SignInProof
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
class SdkAccountDeletionTest {
    private val gateway = FakeAccountGateway(canSignInWithGoogle = true).apply {
        register(OTHER, PASSWORD, uid = "uid-other")
        register(MAIL, PASSWORD, uid = "uid-1")
    }
    private val marker = FakeSignedInAccountDao()
    private val teacher = Account("uid-1", MAIL, AccountProvider.Password, isEmailConfirmed = false)
    private val signedIn = AccountSession.SignedIn(teacher, survivesRestart = true)
    private val expired = AccountSession.SignInExpired(teacher)
    private val rightPassword = SignInProof.Password(PASSWORD)

    /** They come for a deleted account and for one whose sign-in was revoked, for example by a new password. */
    private val revokedCodes = listOf("user-token-expired", "invalid-refresh-token", "invalid-user-token", "token-expired")

    private fun TestScope.scopeForService() = CoroutineScope(
        backgroundScope.coroutineContext + Job() + UnconfinedTestDispatcher(testScheduler),
    )

    private fun TestScope.service(scope: CoroutineScope = scopeForService()) = SdkAccountService(gateway, marker, scope)

    private suspend fun TestScope.signedIn(scope: CoroutineScope = scopeForService()): SdkAccountService {
        gateway.failure = null
        gateway.dropsUserOnFailure = false
        if (!gateway.isRegistered(MAIL)) gateway.register(MAIL, PASSWORD, uid = "uid-1")
        return service(scope).also { assertTrue(it.signIn(MAIL, PASSWORD).isRight()) }.also { gateway.calls.clear() }
    }

    private suspend fun TestScope.signedInWithGoogle(): SdkAccountService {
        gateway.googleAddress = MAIL
        return service().also { assertTrue(it.signInWithGoogle().isRight()) }.also { gateway.calls.clear() }
    }

    /** Every value of the session from now on; the flow must be watched, because it only keeps the last one. */
    private fun TestScope.sessionsOf(sut: SdkAccountService): List<AccountSession> = mutableListOf<AccountSession>().also { seen ->
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { sut.session.collect(seen::add) }
    }

    /** The answer is always let through, or a failing assertion in [block] would wait for the uncancellable call for ever. */
    private suspend fun TestScope.deleteDuring(sut: SdkAccountService, block: suspend () -> Unit): Either<DeleteAccountError, Unit> {
        val gate = CompletableDeferred<Unit>().also { gateway.gate = it }
        val deletion = async { sut.deleteAccount("uid-1") }
        runCurrent()
        gateway.gate = null
        try {
            block()
        } finally {
            gate.complete(Unit)
        }
        return deletion.await()
    }

    @Test
    fun password_confirms_the_account_and_a_wrong_one_does_not() = runTest {
        val sut = signedIn()
        val wrong = ConfirmSignInError.Failed(AccountError.WrongCredentials).left()

        assertEquals(wrong, sut.confirmSignIn(SignInProof.Password("wrong")))
        assertEquals(Unit.right(), sut.confirmSignIn(rightPassword))
        assertEquals(listOf("reauthenticate", "reauthenticate"), gateway.calls)
        assertEquals(wrong, sut.confirmSignIn(SignInProof.Password("")))

        assertEquals(2, gateway.calls.size)
        assertEquals(signedIn, sut.session.value)
        assertFalse(PASSWORD in rightPassword.toString())
    }

    @Test
    fun google_confirms_only_the_signed_in_account_and_never_signs_in() = runTest {
        listOf("user-mismatch", "user-not-found").forEach { code ->
            gateway.unknownUserCode = code
            val sut = signedInWithGoogle()
            val session = sut.session.value

            listOf(OTHER, "nobody@school.org").forEach { chosen ->
                gateway.googleAddress = chosen
                assertEquals(ConfirmSignInError.OtherAccount.left(), sut.confirmSignIn(SignInProof.Google), "$code $chosen")
                assertEquals(session, sut.session.value)
                assertFalse(gateway.isRegistered("nobody@school.org"))
            }
            gateway.googleAddress = MAIL
            assertEquals(Unit.right(), sut.confirmSignIn(SignInProof.Google))

            assertEquals(session, sut.session.value)
            assertFalse("google" in gateway.calls)
        }
    }

    /** Google's answer is about the account that was chosen, not about the signed-in one. */
    @Test
    fun a_disabled_other_google_account_does_not_end_the_session() = runTest {
        val sut = signedInWithGoogle()
        val session = sut.session.value
        gateway.failures["reauthenticate google"] = "user-disabled"

        assertEquals(ConfirmSignInError.OtherAccount.left(), sut.confirmSignIn(SignInProof.Google))

        assertEquals(session, sut.session.value)
        assertEquals("uid-1", gateway.currentUser?.uid)
    }

    @Test
    fun failed_confirmations_change_nothing() = runTest {
        val sut = signedIn()
        mapOf(
            "popup-closed-by-user" to ConfirmSignInError.Cancelled,
            "cancelled" to ConfirmSignInError.Cancelled,
            "popup-blocked" to ConfirmSignInError.PopupBlocked,
            "network-request-failed" to ConfirmSignInError.Failed(AccountError.Offline),
            "google-unavailable" to ConfirmSignInError.Failed(AccountError.Unexpected("google-unavailable")),
        ).forEach { (code, error) ->
            gateway.failure = code
            assertEquals(error.left(), sut.confirmSignIn(SignInProof.Google), code)
        }
        mapOf(
            "network-request-failed" to AccountError.Offline,
            "too-many-requests" to AccountError.TooManyAttempts,
            "user-mismatch" to AccountError.Unexpected("user-mismatch"),
        ).forEach { (code, error) ->
            gateway.failure = code
            assertEquals(ConfirmSignInError.Failed(error).left(), sut.confirmSignIn(rightPassword), code)
        }

        assertEquals(signedIn, sut.session.value)
        assertEquals(teacher, marker.account)
    }

    @Test
    fun confirming_an_account_that_is_gone_or_disabled_expires_it() = runTest {
        listOf(false, true).forEach { dropsUser ->
            (revokedCodes + "user-not-found" + "user-disabled").forEach { code ->
                listOf(SignInProof.Google, rightPassword).forEach { proof ->
                    val case = "$code, SDK drops the user: $dropsUser, $proof"
                    val scope = scopeForService()
                    val sut = signedIn(scope)
                    gateway.dropsUserOnFailure = dropsUser
                    gateway.failure = code

                    assertEquals(ConfirmSignInError.Failed(AccountError.SessionExpired).left(), sut.confirmSignIn(proof), case)

                    assertEquals(expired, sut.session.value, case)
                    scope.cancel()
                }
            }
        }
    }

    /** The web and iOS SDKs call a deleted user a mismatch, so the password was not for "another account". */
    @Test
    fun a_mismatch_for_an_account_deleted_elsewhere_is_expired() = runTest {
        listOf(SignInProof.Google, rightPassword).forEach { proof ->
            val scope = scopeForService()
            val sut = signedIn(scope)
            gateway.googleAddress = MAIL
            gateway.deleteElsewhere(MAIL)

            assertEquals(ConfirmSignInError.Failed(AccountError.SessionExpired).left(), sut.confirmSignIn(proof))

            assertEquals(expired, sut.session.value)
            scope.cancel()
        }
    }

    /** With email enumeration protection the server says "invalid credential" for a deleted account too. */
    @Test
    fun an_invalid_credential_asks_the_own_token_whether_the_account_is_gone() = runTest {
        listOf("invalid-credential", "invalid-login-credentials").forEach { code ->
            val scope = scopeForService()
            val sut = signedIn(scope)
            gateway.wrongPasswordCode = code
            gateway.unknownUserCode = code

            val wrong = ConfirmSignInError.Failed(AccountError.WrongCredentials).left()
            assertEquals(wrong, sut.confirmSignIn(SignInProof.Password("wrong")), code)
            assertEquals(signedIn, sut.session.value, code)

            gateway.deleteElsewhere(MAIL)
            val gone = ConfirmSignInError.Failed(AccountError.SessionExpired).left()
            assertEquals(gone, sut.confirmSignIn(rightPassword), code)
            assertEquals(expired, sut.session.value, code)
            scope.cancel()
        }
    }

    /** Nobody knows whether the choice or the own account is meant, so the teacher is not told "another account". */
    @Test
    fun a_failed_token_renewal_is_the_answer_to_an_unclear_confirmation() = runTest {
        val sut = signedInWithGoogle()
        val session = sut.session.value
        mapOf(
            "network-request-failed" to AccountError.Offline,
            "too-many-requests" to AccountError.TooManyAttempts,
        ).forEach { (code, error) ->
            gateway.failures["token true"] = code
            listOf("user-mismatch", "user-not-found", "user-disabled").forEach { answer ->
                gateway.failures["reauthenticate google"] = answer
                assertEquals(ConfirmSignInError.Failed(error).left(), sut.confirmSignIn(SignInProof.Google), "$answer $code")
            }
        }
        assertEquals(session, sut.session.value)
    }

    @Test
    fun nothing_is_confirmed_without_a_signed_in_user() = runTest {
        val sut = service()
        assertEquals(ConfirmSignInError.Failed(AccountError.NotSignedIn).left(), sut.confirmSignIn(rightPassword))
        assertEquals(emptyList(), gateway.calls)

        sut.signIn(MAIL, PASSWORD)
        val gate = CompletableDeferred<Unit>().also { gateway.gate = it }
        val confirmation = async { sut.confirmSignIn(rightPassword) }
        runCurrent()
        sut.signOut()
        gate.complete(Unit)

        assertEquals(ConfirmSignInError.Failed(AccountError.NotSignedIn).left(), confirmation.await())
        assertEquals(AccountSession.SignedOut, sut.session.value)
    }

    @Test
    fun a_deleted_account_is_signed_out_and_never_expired() = runTest {
        val scope = scopeForService()
        val sut = signedIn(scope)
        val sessions = sessionsOf(sut)

        assertEquals(Unit.right(), sut.deleteAccount("uid-1"))

        assertFalse(gateway.isRegistered(MAIL))
        assertTrue(gateway.isRegistered(OTHER))
        assertEquals(listOf(signedIn, AccountSession.SignedOut), sessions)
        assertNull(marker.account)
        scope.cancel()
        assertEquals(AccountSession.SignedOut, service().session.value)
        assertEquals(DeleteAccountError.Refused(AccountError.NotSignedIn).left(), sut.deleteAccount("uid-1"))
        assertEquals(listOf("delete"), gateway.calls)
    }

    @Test
    fun an_account_the_server_does_not_know_counts_as_deleted() = runTest {
        listOf(false, true).forEach { dropsUser ->
            val scope = scopeForService()
            val sut = signedIn(scope)
            val sessions = sessionsOf(sut)
            gateway.dropsUserOnFailure = dropsUser
            gateway.failure = "user-not-found"

            assertEquals(Unit.right(), sut.deleteAccount("uid-1"), "SDK drops the user: $dropsUser")

            assertEquals(listOf(signedIn, AccountSession.SignedOut), sessions)
            assertNull(gateway.currentUser)
            assertNull(marker.account)
            scope.cancel()
        }
    }

    /** A password changed on another device revokes the sign-in; the account lives on and must not be reported deleted. */
    @Test
    fun a_revoked_sign_in_is_expired_and_not_a_deleted_account() = runTest {
        listOf(false, true).forEach { dropsUser ->
            revokedCodes.forEach { code ->
                val case = "$code, SDK drops the user: $dropsUser"
                val scope = scopeForService()
                val sut = signedIn(scope)
                val sessions = sessionsOf(sut)
                gateway.dropsUserOnFailure = dropsUser
                gateway.failure = code

                assertEquals(DeleteAccountError.Unclear(AccountError.SessionExpired).left(), sut.deleteAccount("uid-1"), case)

                assertTrue(gateway.isRegistered(MAIL), case)
                assertEquals(listOf(signedIn, expired), sessions, case)
                assertNull(gateway.currentUser, case)
                assertEquals(teacher, marker.account, case)
                scope.cancel()
                val restarted = scopeForService()
                assertEquals(expired, service(restarted).session.value, case)
                restarted.cancel()
            }
        }
    }

    @Test
    fun a_deleted_user_whom_the_sdk_does_not_forget_stays_signed_out() = runTest {
        val sut = signedIn()
        val sessions = sessionsOf(sut)
        gateway.dropsUserOnDelete = false
        gateway.failsToSignOut = true

        assertEquals(Unit.right(), sut.deleteAccount("uid-1"))
        gateway.restore()
        runCurrent()

        assertEquals("uid-1", gateway.currentUser?.uid)
        assertEquals(listOf(signedIn, AccountSession.SignedOut), sessions)
        assertNull(marker.account)
        gateway.calls.clear()
        assertEquals(AccountError.NotSignedIn.left(), sut.idToken())
        assertEquals(DeleteAccountError.Refused(AccountError.NotSignedIn).left(), sut.deleteAccount("uid-1"))
        assertEquals(emptyList(), gateway.calls)

        assertTrue(sut.signIn(OTHER, PASSWORD).isRight())
        assertEquals("uid-other", (sut.session.value as AccountSession.SignedIn).account.uid)
    }

    /** Another browser tab can sign in to another account while the marker is being written. */
    @Test
    fun a_user_switched_just_before_the_request_is_not_deleted() = runTest {
        val sut = signedIn()
        marker.onWrite = {
            marker.onWrite = {}
            gateway.switchUser(OTHER)
        }

        assertEquals(DeleteAccountError.Refused(AccountError.NotSignedIn).left(), sut.deleteAccount("uid-1"))

        assertEquals(emptyList(), gateway.calls)
        assertTrue(gateway.isRegistered(MAIL))
        assertTrue(gateway.isRegistered(OTHER))
        assertEquals("uid-other", (sut.session.value as AccountSession.SignedIn).account.uid)
        assertEquals("uid-other", marker.account?.uid)
    }

    @Test
    fun an_account_that_may_still_exist_stays_signed_in() = runTest {
        val sut = signedIn()
        val sessions = sessionsOf(sut)
        mapOf(
            "requires-recent-login" to DeleteAccountError.NeedsFreshSignIn,
            "too-many-requests" to DeleteAccountError.Refused(AccountError.TooManyAttempts),
            "network-request-failed" to DeleteAccountError.Unclear(AccountError.Offline),
            "internal-error" to DeleteAccountError.Unclear(AccountError.Unexpected("internal-error")),
        ).forEach { (code, error) ->
            gateway.failure = code
            assertEquals(error.left(), sut.deleteAccount("uid-1"), code)
            assertEquals(teacher, marker.account, code)
        }
        assertEquals(listOf<AccountSession>(signedIn), sessions)
        assertEquals("uid-1", gateway.currentUser?.uid)

        gateway.failure = null
        assertEquals(Unit.right(), sut.deleteAccount("uid-1"))
        assertEquals(AccountSession.SignedOut, sut.session.value)
    }

    /** Newer web SDKs sign a disabled user out by themselves. The account exists, so it must not look like a sign-out. */
    @Test
    fun a_disabled_user_is_expired_and_never_signed_out() = runTest {
        listOf(false, true).forEach { dropsUser ->
            val scope = scopeForService()
            val sut = signedIn(scope)
            val sessions = sessionsOf(sut)
            gateway.dropsUserOnFailure = dropsUser
            gateway.failure = "user-disabled"

            assertEquals(DeleteAccountError.Refused(AccountError.UserDisabled).left(), sut.deleteAccount("uid-1"))

            assertEquals(listOf(signedIn, expired), sessions, "SDK drops the user: $dropsUser")
            assertEquals(DeleteAccountError.Refused(AccountError.SessionExpired).left(), sut.deleteAccount("uid-1"))
            scope.cancel()
        }
    }

    @Test
    fun nothing_is_sent_for_another_account_or_if_the_marker_cannot_be_cleared() = runTest {
        val sut = signedIn()

        assertEquals(DeleteAccountError.Refused(AccountError.NotSignedIn).left(), sut.deleteAccount("uid-other"))
        marker.failsToWrite = true
        assertEquals(
            DeleteAccountError.Refused(AccountError.Unexpected("account_marker")).left(),
            sut.deleteAccount("uid-1"),
        )

        assertEquals(emptyList(), gateway.calls)
        assertEquals(signedIn, sut.session.value)
        assertEquals(teacher, marker.account)
    }

    /** The marker is gone before the request leaves, so after a kill the missing user reads as signed out. */
    @Test
    fun app_killed_during_the_call() = runTest {
        val scope = scopeForService()
        val sut = signedIn(scope)
        var markerAtRequest: Account? = teacher
        gateway.onRequest = { markerAtRequest = marker.account }

        deleteDuring(sut) {
            // An SDK event in the middle must not store the user again
            gateway.restore()
            runCurrent()
            assertNull(markerAtRequest)
            assertNull(marker.account)
            assertEquals(signedIn, sut.session.value)

            scope.cancel()
            val restarted = scopeForService()
            assertEquals(signedIn, service(restarted).session.value, "The request never arrived")
            restarted.cancel()
            marker.setSignedInAccount(null)
        }

        assertEquals(AccountSession.SignedOut, service().session.value, "The request arrived")
    }

    @Test
    fun a_caller_who_leaves_does_not_stop_the_deletion() = runTest {
        val sut = signedIn()
        val gate = CompletableDeferred<Unit>().also { gateway.gate = it }
        val deletion = launch { sut.deleteAccount("uid-1") }
        runCurrent()

        deletion.cancel()
        gate.complete(Unit)
        deletion.join()

        assertFalse(gateway.isRegistered(MAIL))
        assertEquals(AccountSession.SignedOut, sut.session.value)
        assertNull(marker.account)
    }

    @Test
    fun sign_out_during_the_deletion_does_not_wait_and_is_not_undone() = runTest {
        mapOf(
            null to Unit.right(),
            "network-request-failed" to DeleteAccountError.Unclear(AccountError.Offline).left(),
        ).forEach { (code, answer) ->
            val scope = scopeForService()
            val sut = signedIn(scope)
            gateway.failure = code

            val actual = deleteDuring(sut) {
                assertEquals(Unit.right(), sut.signOut())
                assertEquals(AccountSession.SignedOut, sut.session.value)
            }

            assertEquals(answer, actual)
            assertEquals(code != null, gateway.isRegistered(MAIL))
            assertEquals(AccountSession.SignedOut, sut.session.value)
            assertNull(marker.account)
            scope.cancel()
        }
    }

    @Test
    fun a_failed_sign_out_during_the_deletion_leaves_no_trace_of_the_account() = runTest {
        val sut = signedIn()
        val sessions = sessionsOf(sut)

        val answer = deleteDuring(sut) {
            gateway.failsToSignOut = true
            assertEquals(AccountError.Unexpected("sign_out").left(), sut.signOut())
        }

        assertEquals(Unit.right(), answer)
        assertEquals(listOf(signedIn, AccountSession.SignedOut), sessions)
        assertNull(marker.account)
    }

    @Test
    fun a_sign_out_also_reaches_a_queued_deletion() = runTest {
        val sut = signedIn()
        val gate = CompletableDeferred<Unit>().also { gateway.gate = it }
        val token = async { sut.idToken(forceRefresh = true) }
        runCurrent()
        val deletion = async { sut.deleteAccount("uid-1") }
        runCurrent()

        sut.signOut()
        gate.complete(Unit)
        token.await()

        assertEquals(DeleteAccountError.Refused(AccountError.NotSignedIn).left(), deletion.await())
        assertTrue(gateway.isRegistered(MAIL))
    }

    private companion object {
        const val MAIL = "teacher@school.org"
        const val OTHER = "other@school.org"
        const val PASSWORD = "secret-password"
    }
}
