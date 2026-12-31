package de.felixlf.gradingscale2.account

import arrow.core.left
import arrow.core.right
import de.felixlf.gradingscale2.entities.models.account.Account
import de.felixlf.gradingscale2.entities.models.account.AccountError
import de.felixlf.gradingscale2.entities.models.account.AccountProvider
import de.felixlf.gradingscale2.entities.models.account.AccountSession
import de.felixlf.gradingscale2.entities.models.account.ChangeSignInError
import de.felixlf.gradingscale2.entities.models.account.SignInMethod
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The ways to sign in (#104): the account stays the same whatever is added or removed. */
@OptIn(ExperimentalCoroutinesApi::class)
class SdkSignInMethodsTest {
    private val gateway = FakeAccountGateway(canSignInWithGoogle = true).apply {
        register("other@school.org", "other-password", uid = "uid-other")
        register(MAIL, PASSWORD, uid = UID)
        openConfirmationLink(MAIL)
        googleAddress = GOOGLE
    }
    private val marker = FakeSignedInAccountDao()
    private val password = SignInMethod(AccountProvider.Password, MAIL)
    private val google = SignInMethod(AccountProvider.Google, GOOGLE)
    private val passwordAccount = Account(UID, MAIL, AccountProvider.Password, isEmailConfirmed = true)
    private val linkedAccount = Account(UID, MAIL, AccountProvider.Google, isEmailConfirmed = true)

    private fun TestScope.service(sdk: FakeAccountGateway = gateway) = SdkAccountService(
        gateway = sdk,
        marker = marker,
        scope = CoroutineScope(backgroundScope.coroutineContext + Job() + UnconfinedTestDispatcher(testScheduler)),
    )

    private suspend fun TestScope.signedIn(): SdkAccountService = service().also { it.signIn(MAIL, PASSWORD) }

    private fun assertAccount(account: Account, sut: SdkAccountService) {
        assertEquals(AccountSession.SignedIn(account, survivesRestart = true), sut.session.value)
        assertEquals(account, marker.account)
    }

    @Test
    fun a_way_added_on_another_device_is_read_from_the_server() = runTest {
        val sut = signedIn()
        gateway.addGoogle(MAIL)

        assertEquals(persistentListOf(password, SignInMethod(AccountProvider.Google, MAIL)).right(), sut.signInMethods())

        assertAccount(linkedAccount, sut)
    }

    @Test
    fun google_is_added_to_the_same_account() = runTest {
        val sut = signedIn()

        assertEquals(persistentListOf(password, google).right(), sut.addGoogle(UID))

        assertAccount(linkedAccount, sut)
    }

    @Test
    fun a_password_is_added_for_the_address_of_the_account() = runTest {
        gateway.googleAddress = GOOGLE
        val sut = service().also { it.signInWithGoogle() }
        val address = SignInMethod(AccountProvider.Password, GOOGLE)

        assertEquals(persistentListOf(address, google).right(), sut.addPassword("uid-$GOOGLE", "new-password"))

        assertTrue("add password" in gateway.calls)
        sut.signOut()
        assertEquals("uid-$GOOGLE", sut.signIn(GOOGLE, "new-password").getOrNull()?.uid)
    }

    @Test
    fun a_password_added_on_another_device_is_not_replaced() = runTest {
        gateway.googleAddress = GOOGLE
        val sut = service().also { it.signInWithGoogle() }
        gateway.addPasswordElsewhere(GOOGLE, "from-the-other-device")

        assertTrue(sut.addPassword("uid-$GOOGLE", "new-password").isRight())

        assertFalse("add password" in gateway.calls)
        sut.signOut()
        assertTrue(sut.signIn(GOOGLE, "from-the-other-device").isRight())
    }

    /** The rules refuse the sync of a password sign-in with an unconfirmed address, which "Google" would hide. */
    @Test
    fun nothing_is_added_while_the_address_is_unconfirmed() = runTest {
        val sdk = FakeAccountGateway(canSignInWithGoogle = true).apply {
            register(MAIL, PASSWORD, uid = UID)
            googleAddress = GOOGLE
        }
        val sut = service(sdk).also { it.signIn(MAIL, PASSWORD) }

        assertEquals(ChangeSignInError.EmailNotConfirmed.left(), sut.addGoogle(UID))
        assertEquals(ChangeSignInError.EmailNotConfirmed.left(), sut.addPassword(UID, "new-password"))

        assertFalse("add google" in sdk.calls)
        assertFalse("add password" in sdk.calls)
        assertEquals(AccountProvider.Password, (sut.session.value as AccountSession.SignedIn).account.provider)
    }

    @Test
    fun a_name_from_google_is_removed_also_when_the_caller_leaves() = runTest {
        gateway.googleSendsProfile = true
        val sut = signedIn()
        val answer = CompletableDeferred<Unit>().also { gateway.gate = it }
        val adding = launch { sut.addGoogle(UID) }
        runCurrent()

        adding.cancel()
        runCurrent()
        answer.complete(Unit)
        gateway.gate = null
        adding.join()

        assertFalse(gateway.hasProfile(MAIL))
    }

    @Test
    fun an_empty_password_is_not_sent() = runTest {
        val sut = signedIn()

        assertEquals(ChangeSignInError.Failed(AccountError.WeakPassword).left(), sut.addPassword(UID, ""))

        assertFalse(gateway.calls.any { it.startsWith("add password") })
    }

    @Test
    fun a_name_that_came_with_google_is_removed() = runTest {
        gateway.googleSendsProfile = true
        val sut = signedIn()

        sut.addGoogle(UID)

        assertFalse(gateway.hasProfile(MAIL))
    }

    @Test
    fun a_google_account_of_somebody_else_is_refused() = runTest {
        gateway.addGoogle(GOOGLE)
        val sut = signedIn()

        assertEquals(ChangeSignInError.UsedByAnotherAccount.left(), sut.addGoogle(UID))

        assertAccount(passwordAccount, sut)
        assertEquals(persistentListOf(password).right(), sut.signInMethods())
    }

    @Test
    fun adding_what_is_there_already_succeeds() = runTest {
        val sut = signedIn()
        gateway.addGoogle(MAIL)

        val both = persistentListOf(password, SignInMethod(AccountProvider.Google, MAIL))
        assertEquals(both, sut.addPassword(UID, "another-password").getOrNull())
        assertFalse("add password" in gateway.calls)
        gateway.failures["add google"] = "provider-already-linked"

        assertTrue(sut.addGoogle(UID).isRight())
    }

    @Test
    fun what_the_teacher_or_the_server_answers_leaves_the_session() = runTest {
        val sut = signedIn()
        val answers = mapOf(
            "popup-closed-by-user" to ChangeSignInError.Cancelled,
            "user-cancelled" to ChangeSignInError.Cancelled,
            "browser-not-opened" to ChangeSignInError.Failed(AccountError.Unexpected("browser-not-opened")),
            "popup-blocked" to ChangeSignInError.PopupBlocked,
            "requires-recent-login" to ChangeSignInError.NeedsFreshSignIn,
            "email-already-in-use" to ChangeSignInError.UsedByAnotherAccount,
            "account-exists-with-different-credential" to ChangeSignInError.UsedByAnotherAccount,
            "network-request-failed" to ChangeSignInError.Failed(AccountError.Offline),
            // About the Google account that was chosen: the own token still works
            "user-disabled" to ChangeSignInError.Failed(AccountError.UserDisabled),
        )

        answers.forEach { (code, error) ->
            gateway.failures["add google"] = code

            assertEquals(error.left(), sut.addGoogle(UID), code)

            assertAccount(passwordAccount, sut)
        }
    }

    @Test
    fun a_refused_own_token_ends_the_session() = runTest {
        val sut = signedIn()
        gateway.failure = "user-token-expired"

        assertEquals(ChangeSignInError.Failed(AccountError.SessionExpired).left(), sut.addPassword(UID, "new-password"))

        assertEquals(AccountSession.SignInExpired(passwordAccount), sut.session.value)
    }

    @Test
    fun google_is_removed_and_the_password_stays() = runTest {
        val sut = signedIn()
        sut.addGoogle(UID)

        assertEquals(persistentListOf(password).right(), sut.removeSignInMethod(UID, AccountProvider.Google))

        assertAccount(passwordAccount, sut)
    }

    @Test
    fun the_password_is_removed_and_google_stays() = runTest {
        val sut = signedIn()
        sut.addGoogle(UID)

        assertEquals(persistentListOf(google).right(), sut.removeSignInMethod(UID, AccountProvider.Password))

        assertAccount(linkedAccount, sut)
    }

    @Test
    fun the_last_way_is_never_removed() = runTest {
        val sut = signedIn()

        assertEquals(ChangeSignInError.LastMethod.left(), sut.removeSignInMethod(UID, AccountProvider.Password))

        assertFalse("remove Password" in gateway.calls)
    }

    @Test
    fun a_removal_asks_the_server_what_is_left() = runTest {
        val sut = signedIn()
        sut.addGoogle(UID)
        gateway.removeElsewhere(MAIL, AccountProvider.Password)

        assertEquals(ChangeSignInError.LastMethod.left(), sut.removeSignInMethod(UID, AccountProvider.Google))

        assertFalse("remove Google" in gateway.calls)
    }

    @Test
    fun removing_what_is_not_there_succeeds_without_a_request() = runTest {
        val sut = signedIn()

        assertEquals(persistentListOf(password).right(), sut.removeSignInMethod(UID, AccountProvider.Google))

        assertFalse("remove Google" in gateway.calls)
    }

    @Test
    fun a_change_goes_on_when_its_caller_leaves() = runTest {
        val sut = signedIn()
        val answer = CompletableDeferred<Unit>().also { gateway.gate = it }
        val adding = launch { sut.addGoogle(UID) }
        runCurrent()

        adding.cancel()
        runCurrent()
        answer.complete(Unit)
        adding.join()

        assertAccount(linkedAccount, sut)
    }

    @Test
    fun nobody_signed_in_changes_nothing() = runTest {
        val sut = service()
        val notSignedIn = ChangeSignInError.Failed(AccountError.NotSignedIn).left()

        assertEquals(AccountError.NotSignedIn.left(), sut.signInMethods())
        assertEquals(notSignedIn, sut.addGoogle(UID))
        assertEquals(notSignedIn, sut.addPassword(UID, "new-password"))
        assertEquals(notSignedIn, sut.removeSignInMethod(UID, AccountProvider.Google))
    }

    /** Another browser tab can sign in somebody else while this one still shows the first account. */
    @Test
    fun another_account_signed_in_meanwhile_is_not_changed() = runTest {
        val sut = signedIn()
        gateway.switchUser("other@school.org")
        gateway.calls.clear()
        val refused = ChangeSignInError.Failed(AccountError.NotSignedIn).left()

        assertEquals(refused, sut.addPassword(UID, "new-password"))
        assertEquals(refused, sut.addGoogle(UID))
        assertEquals(refused, sut.removeSignInMethod(UID, AccountProvider.Password))

        assertEquals(emptyList(), gateway.calls)
    }

    @Test
    fun without_google_it_cannot_be_added() = runTest {
        val sdk = FakeAccountGateway(canSignInWithGoogle = false).apply { register(MAIL, PASSWORD) }
        val sut = service(sdk).also { it.signIn(MAIL, PASSWORD) }

        assertFalse(sut.canAddGoogle)
        assertTrue(sut.addGoogle(UID).isLeft())

        assertFalse("add google" in sdk.calls)
    }

    private companion object {
        const val UID = "uid-1"
        const val MAIL = "teacher@school.org"
        const val GOOGLE = "google@school.org"
        const val PASSWORD = "secret-password"
    }
}
