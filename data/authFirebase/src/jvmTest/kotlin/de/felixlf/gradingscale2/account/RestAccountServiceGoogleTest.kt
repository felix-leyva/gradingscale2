package de.felixlf.gradingscale2.account

import arrow.core.left
import de.felixlf.gradingscale2.account.browser.BrowserHandOff
import de.felixlf.gradingscale2.account.browser.FakeSignInPage
import de.felixlf.gradingscale2.entities.models.account.Account
import de.felixlf.gradingscale2.entities.models.account.AccountError
import de.felixlf.gradingscale2.entities.models.account.AccountProvider
import de.felixlf.gradingscale2.entities.models.account.AccountSession
import de.felixlf.gradingscale2.entities.models.account.ProviderSignInError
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

    private companion object {
        const val TEACHER = "teacher@school.test"
    }
}
