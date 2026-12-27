package de.felixlf.gradingscale2.account

import arrow.core.left
import arrow.core.right
import de.felixlf.gradingscale2.account.browser.BrowserHandOff
import de.felixlf.gradingscale2.account.browser.FakeSignInPage
import de.felixlf.gradingscale2.entities.models.account.Account
import de.felixlf.gradingscale2.entities.models.account.AccountError
import de.felixlf.gradingscale2.entities.models.account.AccountProvider
import de.felixlf.gradingscale2.entities.models.account.AccountSession
import de.felixlf.gradingscale2.entities.models.account.ConfirmSignInError
import de.felixlf.gradingscale2.entities.models.account.DeleteAccountError
import de.felixlf.gradingscale2.entities.models.account.ProviderSignInError
import de.felixlf.gradingscale2.entities.models.account.SignInProof
import de.felixlf.gradingscale2.secrets.EncryptedFileSecretStore
import de.felixlf.gradingscale2.secrets.FakeKeyProtector
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import java.net.URI
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@Suppress("ktlint:standard:function-naming")
class RestAccountServiceGoogleTest {
    private val folder = createTempDirectory("account")
    private val keyProtector = FakeKeyProtector()
    private val server = FakeAuthServer()
    private val page = FakeSignInPage()

    @AfterTest
    fun tearDown() {
        folder.toFile().deleteRecursively()
    }

    private fun createSUT() = testAccountService(
        server = server,
        store = EncryptedFileSecretStore(folder.resolve("account.bin"), listOf(keyProtector)),
        browser = BrowserHandOff(URI("https://school.test/desktop-signin"), page, Dispatchers.IO),
    )

    private fun test(block: suspend CoroutineScope.() -> Unit) = runBlocking { withTimeout(60_000) { block() } }

    private fun googleUser() = server.addUser(TEACHER).also { it.isVerified = true }

    /** What the web page holds after Google: a refresh token of the same project. */
    private fun pageToken(user: FakeAuthServer.User) = server.issueRefreshToken(user)

    private val teacher = Account("uid-1", TEACHER, AccountProvider.Google, isEmailConfirmed = true)

    @Test
    fun google_signs_in_with_the_token_of_the_page_and_survives_a_restart() = test {
        val user = googleUser()
        val sut = createSUT()
        assertTrue(sut.canSignInWithGoogle)

        val result = async { sut.signInWithGoogle() }
        val address = page.awaitOpened()
        assertNotNull(sut.browserSignIn.first { it != null })
        page.answer(address, pageToken(user))

        assertEquals(teacher, result.await().getOrNull())
        assertNull(sut.browserSignIn.value)
        assertEquals(AccountSession.SignedIn(teacher, survivesRestart = true), sut.session.value)
        assertEquals(AccountSession.SignedIn(teacher, survivesRestart = true), createSUT().session.value)
        assertEquals(listOf("token", "lookup"), server.methods)
        assertTrue(sut.idToken().isRight())
    }

    @Test
    fun a_token_which_the_server_refuses_changes_nothing() = test {
        server.addUser("colleague@school.test")
        val sut = createSUT()
        sut.signIn("colleague@school.test", FakeAuthServer.PASSWORD)
        val before = sut.session.value

        val result = async { sut.signInWithGoogle() }
        page.answer(page.awaitOpened(), "made-up-token")

        val refused = ProviderSignInError.Failed(AccountError.Unexpected("INVALID_REFRESH_TOKEN"))
        assertEquals(refused.left(), result.await())
        assertEquals(before, sut.session.value)
    }

    @Test
    fun a_sign_out_during_the_wait_drops_the_answer() = test {
        val user = googleUser()
        val sut = createSUT()
        val result = async { sut.signInWithGoogle() }
        val address = page.awaitOpened()

        sut.signOut()
        page.answer(address, pageToken(user))

        assertEquals(ProviderSignInError.Failed(AccountError.NotSignedIn).left(), result.await())
        assertEquals(AccountSession.SignedOut, sut.session.value)
    }

    @Test
    fun other_calls_do_not_wait_for_the_browser() = test {
        server.addUser("colleague@school.test")
        val sut = createSUT()
        val result = async { sut.signInWithGoogle() }
        page.awaitOpened()

        assertTrue(sut.signIn("colleague@school.test", FakeAuthServer.PASSWORD).isRight())
        sut.cancelBrowserSignIn()

        assertEquals(ProviderSignInError.Cancelled.left(), result.await())
    }

    private suspend fun CoroutineScope.signedInWithGoogle(user: FakeAuthServer.User): RestAccountService {
        val sut = createSUT()
        val result = async { sut.signInWithGoogle() }
        page.answer(page.awaitOpened(), pageToken(user))
        assertEquals(teacher, result.await().getOrNull())
        return sut
    }

    @Test
    fun a_google_account_is_deleted_with_its_stored_token() = test {
        signedInWithGoogle(googleUser())
        val restarted = createSUT()

        assertEquals(Unit.right(), restarted.deleteAccount("uid-1"))

        assertTrue(server.users.isEmpty())
        assertEquals(AccountSession.SignedOut, restarted.session.value)
        assertEquals(AccountSession.SignedOut, createSUT().session.value)
    }

    private fun CoroutineScope.confirmation(sut: RestAccountService) = async { sut.confirmSignIn(SignInProof.Google) }

    private val signedIn = AccountSession.SignedIn(teacher, survivesRestart = true)

    @Test
    fun an_old_google_sign_in_is_confirmed_through_the_page_and_then_deleted() = test {
        val user = googleUser()
        val sut = signedInWithGoogle(user)
        server.rejections["delete"] = FakeAuthServer.Rejection(400, "CREDENTIAL_TOO_OLD_LOGIN_AGAIN")
        assertEquals(DeleteAccountError.NeedsFreshSignIn.left(), sut.deleteAccount("uid-1"))
        server.rejections.remove("delete")

        val result = confirmation(sut)
        val address = page.awaitOpened()
        assertTrue(address.fragment.endsWith("&confirm=1"))
        assertNotNull(sut.browserSignIn.first { it != null })
        page.answer(address, pageToken(user))

        assertEquals(Unit.right(), result.await())
        assertEquals(signedIn, sut.session.value)
        assertEquals(Unit.right(), sut.deleteAccount("uid-1"))
    }

    @Test
    fun confirming_with_another_google_account_keeps_the_own_one() = test {
        val sut = signedInWithGoogle(googleUser())
        val colleague = server.addUser("colleague@school.test")

        val result = confirmation(sut)
        page.answer(page.awaitOpened(), pageToken(colleague))

        assertEquals(ConfirmSignInError.OtherAccount.left(), result.await())
        assertEquals(signedIn, sut.session.value)
        assertEquals(signedIn, createSUT().session.value)
        assertEquals("uid-1", sut.idToken().getOrNull()?.uid)
    }

    @Test
    fun a_token_of_an_account_which_is_gone_is_another_account() = test {
        val sut = signedInWithGoogle(googleUser())
        val created = server.addUser("new@school.test")
        val token = pageToken(created)
        server.users -= created

        val result = confirmation(sut)
        page.answer(page.awaitOpened(), token)

        assertEquals(ConfirmSignInError.OtherAccount.left(), result.await())
        assertEquals(signedIn, sut.session.value)
    }

    @Test
    fun confirming_an_account_which_was_deleted_elsewhere_ends_the_session() = test {
        val user = googleUser()
        val sut = signedInWithGoogle(user)
        // Added first: the fake numbers its users by how many there are.
        val newAccount = server.addUser(TEACHER)
        server.users -= user

        val result = confirmation(sut)
        page.answer(page.awaitOpened(), pageToken(newAccount))

        assertEquals(ConfirmSignInError.Failed(AccountError.SessionExpired).left(), result.await())
        assertEquals(AccountSession.SignInExpired(teacher), sut.session.value)
    }

    @Test
    fun an_offline_answer_is_no_other_account() = test {
        val user = googleUser()
        val sut = signedInWithGoogle(user)
        val result = confirmation(sut)
        val address = page.awaitOpened()

        server.isOffline = true
        page.answer(address, pageToken(user))

        assertEquals(ConfirmSignInError.Failed(AccountError.Offline).left(), result.await())
        assertEquals(signedIn, sut.session.value)
    }

    @Test
    fun a_sign_out_during_the_wait_drops_the_confirmation() = test {
        val user = googleUser()
        val sut = signedInWithGoogle(user)
        val result = confirmation(sut)
        val address = page.awaitOpened()

        sut.signOut()
        page.answer(address, pageToken(user))

        assertEquals(ConfirmSignInError.Failed(AccountError.NotSignedIn).left(), result.await())
        assertEquals(AccountSession.SignedOut, sut.session.value)
    }

    @Test
    fun a_sign_out_during_the_exchange_drops_the_confirmation() = test {
        val user = googleUser()
        val sut = signedInWithGoogle(user)
        val result = confirmation(sut)
        val address = page.awaitOpened()
        val hold = FakeAuthServer.Hold().also { server.holds["lookup"] = it }
        page.answer(address, pageToken(user))
        hold.arrived.await()

        sut.signOut()
        hold.release.complete(Unit)

        assertEquals(ConfirmSignInError.Failed(AccountError.NotSignedIn).left(), result.await())
        assertEquals(AccountSession.SignedOut, sut.session.value)
        assertEquals(AccountSession.SignedOut, createSUT().session.value)
    }

    @Test
    fun another_sign_in_during_the_wait_is_not_confirmed_by_the_old_account() = test {
        val user = googleUser()
        val sut = signedInWithGoogle(user)
        server.addUser("colleague@school.test")
        val result = confirmation(sut)
        val address = page.awaitOpened()

        sut.signIn("colleague@school.test", FakeAuthServer.PASSWORD)
        page.answer(address, pageToken(user))

        assertTrue(result.await().isLeft())
        assertEquals("uid-2", sut.idToken().getOrNull()?.uid)
    }

    @Test
    fun a_closed_wait_is_a_cancelled_confirmation() = test {
        val sut = signedInWithGoogle(googleUser())
        val result = confirmation(sut)
        page.awaitOpened()

        sut.cancelBrowserSignIn()

        assertEquals(ConfirmSignInError.Cancelled.left(), result.await())
        assertEquals(signedIn, sut.session.value)
    }

    @Test
    fun nobody_signed_in_has_nothing_to_confirm() = test {
        val notSignedIn = ConfirmSignInError.Failed(AccountError.NotSignedIn)

        assertEquals(notSignedIn.left(), createSUT().confirmSignIn(SignInProof.Google))
        assertNull(createSUT().browserSignIn.value)
    }

    @Test
    fun a_deletion_during_the_wait_drops_the_answer_of_another_account() = test {
        val sut = signedInWithGoogle(googleUser())
        val colleague = server.addUser("colleague@school.test")
        val result = async { sut.signInWithGoogle() }
        val address = page.awaitOpened()

        assertEquals(Unit.right(), sut.deleteAccount("uid-1"))
        page.answer(address, pageToken(colleague))

        assertEquals(ProviderSignInError.Failed(AccountError.NotSignedIn).left(), result.await())
        assertEquals(AccountSession.SignedOut, sut.session.value)
        assertEquals(AccountSession.SignedOut, createSUT().session.value)
    }

    @Test
    fun an_answer_during_the_deletion_does_not_bring_the_account_back() = test {
        val user = googleUser()
        val sut = signedInWithGoogle(user)
        val result = async { sut.signInWithGoogle() }
        val address = page.awaitOpened()
        val hold = FakeAuthServer.Hold().also { server.holds["delete"] = it }
        val deletion = async { sut.deleteAccount("uid-1") }
        hold.arrived.await()

        page.answer(address, pageToken(user))
        sut.browserSignIn.first { it == null }
        hold.release.complete(Unit)

        assertEquals(Unit.right(), deletion.await())
        assertTrue(result.await().isLeft())
        assertEquals(AccountSession.SignedOut, sut.session.value)
        assertEquals(AccountSession.SignedOut, createSUT().session.value)
    }

    @Test
    fun a_deletion_after_the_browser_changed_the_account_deletes_nobody() = test {
        val sut = signedInWithGoogle(googleUser())
        val colleague = server.addUser("colleague@school.test")
        val result = async { sut.signInWithGoogle() }
        page.answer(page.awaitOpened(), pageToken(colleague))
        assertEquals("uid-2", result.await().getOrNull()?.uid)

        assertEquals(DeleteAccountError.Refused(AccountError.NotSignedIn).left(), sut.deleteAccount("uid-1"))

        assertEquals(listOf("uid-1", "uid-2"), server.users.map { it.uid })
        assertEquals("uid-2", sut.idToken().getOrNull()?.uid)
    }

    private companion object {
        const val TEACHER = "teacher@school.test"
    }
}
