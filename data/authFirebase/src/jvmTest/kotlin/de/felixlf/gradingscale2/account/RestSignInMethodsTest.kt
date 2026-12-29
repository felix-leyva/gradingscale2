package de.felixlf.gradingscale2.account

import arrow.core.left
import arrow.core.right
import de.felixlf.gradingscale2.entities.models.account.AccountError
import de.felixlf.gradingscale2.entities.models.account.AccountProvider
import de.felixlf.gradingscale2.entities.models.account.AccountSession
import de.felixlf.gradingscale2.entities.models.account.ChangeSignInError
import de.felixlf.gradingscale2.entities.models.account.SignInMethod
import de.felixlf.gradingscale2.secrets.EncryptedFileSecretStore
import de.felixlf.gradingscale2.secrets.FakeKeyProtector
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.runBlocking
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The ways to sign in on desktop (#104). */
@Suppress("ktlint:standard:function-naming")
class RestSignInMethodsTest {
    private val folder = createTempDirectory("account")
    private val server = FakeAuthServer()
    private val user = server.addUser(TEACHER).also { it.isVerified = true }

    /** One for all services, or a later one could not open the file of an earlier one. */
    private val protector = FakeKeyProtector()
    private val password = SignInMethod(AccountProvider.Password, TEACHER)
    private val google = SignInMethod(AccountProvider.Google, GOOGLE)

    @AfterTest
    fun tearDown() {
        folder.toFile().deleteRecursively()
    }

    private fun createSUT() = testAccountService(
        server = server,
        store = EncryptedFileSecretStore(folder.resolve("account.bin"), listOf(protector)),
    )

    private suspend fun signedIn() = createSUT().also { it.signIn(TEACHER, FakeAuthServer.PASSWORD) }

    private fun providerOf(session: AccountSession) = (session as AccountSession.SignedIn).account.provider

    private fun updates() = server.methods.count { it == "update" }

    @Test
    fun a_way_added_elsewhere_is_listed_and_remembered() = runBlocking<Unit> {
        val sut = signedIn()
        user.googleEmail = GOOGLE

        assertEquals(persistentListOf(password, google).right(), sut.signInMethods())

        assertEquals(AccountProvider.Google, providerOf(sut.session.value))
        assertEquals(AccountProvider.Google, providerOf(createSUT().session.value))
    }

    @Test
    fun a_password_sign_in_to_a_linked_account_knows_about_google() = runBlocking<Unit> {
        user.googleEmail = GOOGLE

        assertEquals(AccountProvider.Google, providerOf(signedIn().session.value))
    }

    @Test
    fun a_password_is_added_for_the_address_of_the_account() = runBlocking<Unit> {
        user.googleEmail = GOOGLE
        val sut = signedIn()
        user.password = null

        assertEquals(persistentListOf(google, password).right(), sut.addPassword(user.uid, "new-password"))

        val request = server.requests.last { it.url.encodedPath.endsWith(":update") }
        assertEquals(TEACHER, server.fieldsOf(request)["email"])
        assertEquals("new-password", user.password)
        // The old refresh token is revoked: the one of the answer has to be kept
        assertTrue(createSUT().idToken(forceRefresh = true).isRight())
    }

    @Test
    fun no_password_is_added_while_the_address_is_unconfirmed() = runBlocking<Unit> {
        user.googleEmail = GOOGLE
        val sut = signedIn()
        user.password = null
        user.isVerified = false

        assertEquals(ChangeSignInError.EmailNotConfirmed.left(), sut.addPassword(user.uid, "new-password"))

        assertNull(user.password)
        assertEquals(0, updates())
    }

    @Test
    fun reading_the_ways_also_learns_that_the_address_is_confirmed() = runBlocking<Unit> {
        user.isVerified = false
        val sut = signedIn()
        user.isVerified = true

        sut.signInMethods()

        assertTrue((createSUT().session.value as AccountSession.SignedIn).account.isEmailConfirmed)
    }

    @Test
    fun a_password_that_is_there_is_not_replaced() = runBlocking<Unit> {
        val sut = signedIn()

        assertEquals(persistentListOf(password).right(), sut.addPassword(user.uid, "new-password"))

        assertEquals(FakeAuthServer.PASSWORD, user.password)
        assertEquals(0, updates())
    }

    @Test
    fun google_is_removed_and_forgotten() = runBlocking<Unit> {
        user.googleEmail = GOOGLE
        val sut = signedIn()

        assertEquals(persistentListOf(password).right(), sut.removeSignInMethod(user.uid, AccountProvider.Google))

        assertNull(user.googleEmail)
        assertEquals(AccountProvider.Password, providerOf(sut.session.value))
        assertEquals(AccountProvider.Password, providerOf(createSUT().session.value))
    }

    @Test
    fun the_password_is_removed_and_google_stays() = runBlocking<Unit> {
        user.googleEmail = GOOGLE
        val sut = signedIn()

        assertEquals(persistentListOf(google).right(), sut.removeSignInMethod(user.uid, AccountProvider.Password))

        assertNull(user.password)
        assertEquals(AccountProvider.Google, providerOf(sut.session.value))
    }

    @Test
    fun the_last_way_is_never_removed() = runBlocking<Unit> {
        val sut = signedIn()

        assertEquals(ChangeSignInError.LastMethod.left(), sut.removeSignInMethod(user.uid, AccountProvider.Password))

        assertEquals(0, updates())
    }

    @Test
    fun the_server_can_ask_for_a_recent_sign_in() = runBlocking<Unit> {
        user.googleEmail = GOOGLE
        val sut = signedIn()
        user.password = null
        server.rejections["update"] = FakeAuthServer.Rejection(400, "CREDENTIAL_TOO_OLD_LOGIN_AGAIN")

        assertEquals(ChangeSignInError.NeedsFreshSignIn.left(), sut.addPassword(user.uid, "new-password"))

        assertTrue(sut.session.value is AccountSession.SignedIn)
    }

    @Test
    fun an_id_token_the_server_refuses_is_renewed_once() = runBlocking<Unit> {
        user.googleEmail = GOOGLE
        val sut = signedIn()
        server.forgetIdTokens()

        assertEquals(persistentListOf(google).right(), sut.removeSignInMethod(user.uid, AccountProvider.Password))
    }

    @Test
    fun offline_changes_nothing() = runBlocking<Unit> {
        user.googleEmail = GOOGLE
        val sut = signedIn()
        server.isOffline = true

        assertEquals(AccountError.Offline.left(), sut.signInMethods())
        assertEquals(ChangeSignInError.Failed(AccountError.Offline).left(), sut.removeSignInMethod(user.uid, AccountProvider.Google))

        assertEquals(GOOGLE, user.googleEmail)
        assertEquals(AccountProvider.Google, providerOf(sut.session.value))
    }

    @Test
    fun another_account_than_the_shown_one_is_not_changed() = runBlocking<Unit> {
        user.googleEmail = GOOGLE
        val sut = signedIn()
        val refused = ChangeSignInError.Failed(AccountError.NotSignedIn).left()
        val asked = server.methods.size

        assertEquals(refused, sut.addPassword("uid-somebody-else", "new-password"))
        assertEquals(refused, sut.removeSignInMethod("uid-somebody-else", AccountProvider.Google))

        assertEquals(asked, server.methods.size)
        assertEquals(GOOGLE, user.googleEmail)
    }

    @Test
    fun nobody_signed_in_asks_nothing() = runBlocking<Unit> {
        val sut = createSUT()

        assertEquals(ChangeSignInError.Failed(AccountError.NotSignedIn).left(), sut.addPassword(user.uid, "new-password"))

        assertEquals(emptyList(), server.methods)
    }

    @Test
    fun google_cannot_be_connected_on_desktop() = runBlocking<Unit> {
        val sut = signedIn()

        assertFalse(sut.canAddGoogle)
        assertTrue(sut.addGoogle(user.uid).isLeft())
    }

    private companion object {
        const val TEACHER = "teacher@school.org"
        const val GOOGLE = "google@school.org"
    }
}
