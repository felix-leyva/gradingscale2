package de.felixlf.gradingscale2.account

import arrow.core.left
import arrow.core.right
import de.felixlf.gradingscale2.entities.models.account.Account
import de.felixlf.gradingscale2.entities.models.account.AccountError
import de.felixlf.gradingscale2.entities.models.account.AccountProvider
import de.felixlf.gradingscale2.entities.models.account.AccountSession
import de.felixlf.gradingscale2.entities.models.account.ProviderSignInError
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
class SdkAccountGoogleTest {
    private val gateway = FakeAccountGateway(canSignInWithGoogle = true).apply {
        register("other@school.org", "other-password", uid = "uid-other")
        register(MAIL, PASSWORD, uid = "uid-1")
        googleAddress = GOOGLE
    }
    private val marker = FakeSignedInAccountDao()
    private val teacher = Account("uid-$GOOGLE", GOOGLE, AccountProvider.Google, isEmailConfirmed = true)

    /** What each code of the SDK is for the teacher. */
    private val failures = mapOf(
        "popup-closed-by-user" to ProviderSignInError.Cancelled,
        "user-cancelled" to ProviderSignInError.Cancelled,
        "browser-not-opened" to ProviderSignInError.BrowserNotOpened,
        "popup-blocked" to ProviderSignInError.PopupBlocked,
        "network-request-failed" to ProviderSignInError.Failed(AccountError.Offline),
        "account-exists-with-different-credential" to ProviderSignInError.EmailHasOtherSignIn(GOOGLE),
    )

    private fun TestScope.scopeForService() = CoroutineScope(
        backgroundScope.coroutineContext + Job() + UnconfinedTestDispatcher(testScheduler),
    )

    private fun TestScope.service(sdk: FakeAccountGateway = gateway, scope: CoroutineScope = scopeForService()) =
        SdkAccountService(sdk, marker, scope)

    @Test
    fun google_sign_in_is_kept_across_a_restart() = runTest {
        val scope = scopeForService()
        val sut = service(scope = scope)

        assertTrue(sut.canSignInWithGoogle)
        assertEquals(teacher.right(), sut.signInWithGoogle())

        val session = AccountSession.SignedIn(teacher, survivesRestart = true)
        assertEquals(session, sut.session.value)
        assertEquals(teacher, marker.account)
        scope.cancel()
        assertEquals(session, service().session.value)
    }

    @Test
    fun expired_google_sign_in_offers_google_and_works_again() = runTest {
        val sut = service()
        sut.signInWithGoogle()
        gateway.failure = "user-token-expired"
        sut.idToken(forceRefresh = true)
        assertEquals(AccountSession.SignInExpired(teacher), sut.session.value)
        gateway.failure = null

        assertEquals(teacher.right(), sut.signInWithGoogle())

        assertEquals(AccountSession.SignedIn(teacher, survivesRestart = true), sut.session.value)
    }

    @Test
    fun failed_sign_in_changes_nothing_when_signed_out() = runTest {
        val sut = service()

        failures.forEach { (code, error) ->
            gateway.failure = code
            gateway.failureEmail = GOOGLE

            assertEquals(error.left(), sut.signInWithGoogle(), code)

            assertEquals(AccountSession.SignedOut, sut.session.value, code)
            assertEquals(0, marker.writes, code)
            assertNull(gateway.currentUser, code)
        }

        gateway.failure = null
        assertTrue(sut.signIn(MAIL, PASSWORD).isRight(), "the queue is free again")
    }

    @Test
    fun failed_sign_in_changes_nothing_when_expired() = runTest {
        val sut = service()
        sut.signIn(MAIL, PASSWORD)
        gateway.dropUser()
        val expired = sut.session.value
        val writes = marker.writes

        failures.forEach { (code, error) ->
            gateway.failure = code
            gateway.failureEmail = GOOGLE

            assertEquals(error.left(), sut.signInWithGoogle(), code)

            assertEquals(expired, sut.session.value, code)
            assertEquals(writes, marker.writes, code)
            assertNull(gateway.currentUser, code)
        }

        gateway.failure = null
        assertTrue(sut.signIn(MAIL, PASSWORD).isRight(), "the queue is free again")
    }

    @Test
    fun sign_out_while_the_dialog_is_open_wins() = runTest {
        val scope = scopeForService()
        val sut = service(scope = scope)
        val dialog = CompletableDeferred<Unit>().also { gateway.gate = it }
        val signIn = async { sut.signInWithGoogle() }
        runCurrent()

        sut.signOut()
        dialog.complete(Unit)

        assertEquals(ProviderSignInError.Failed(AccountError.NotSignedIn).left(), signIn.await())
        assertEquals(AccountSession.SignedOut, sut.session.value)
        assertNull(marker.account)
        assertNull(gateway.currentUser)
        scope.cancel()
        assertEquals(AccountSession.SignedOut, service().session.value)
    }

    @Test
    fun sign_in_goes_on_when_its_caller_leaves() = runTest {
        val sut = service()
        val answer = CompletableDeferred<Unit>().also { gateway.gate = it }
        val signIn = launch { sut.signInWithGoogle() }
        runCurrent()

        signIn.cancel()
        runCurrent()
        answer.complete(Unit)
        signIn.join()

        assertEquals(AccountSession.SignedIn(teacher, survivesRestart = true), sut.session.value)
        assertEquals(teacher, marker.account)
    }

    /** The other device used Google with the same address, so nobody opens the link of the mail any more. */
    @Test
    fun account_that_became_a_google_one_elsewhere_is_seen_on_reload() = runTest {
        val sut = service()
        assertFalse(sut.signIn(MAIL, PASSWORD).getOrNull()!!.isEmailConfirmed)
        gateway.addGoogle(MAIL)

        val reloaded = Account("uid-1", MAIL, AccountProvider.Google, isEmailConfirmed = true)
        assertEquals(reloaded.right(), sut.reload())

        assertEquals(AccountSession.SignedIn(reloaded, survivesRestart = true), sut.session.value)
    }

    @Test
    fun without_google_nothing_is_asked() = runTest {
        val sdk = FakeAccountGateway(canSignInWithGoogle = false)
        val sut = service(sdk)

        assertFalse(sut.canSignInWithGoogle)
        assertEquals(ProviderSignInError.Failed(AccountError.Unexpected("google-unavailable")).left(), sut.signInWithGoogle())

        assertEquals(emptyList(), sdk.calls)
        assertEquals(AccountSession.SignedOut, sut.session.value)
    }

    private companion object {
        const val MAIL = "teacher@school.org"
        const val GOOGLE = "google@school.org"
        const val PASSWORD = "secret-password"
    }
}
