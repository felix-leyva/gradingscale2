package de.felixlf.gradingscale2.account

import de.felixlf.gradingscale2.account.browser.BrowserHandOff
import de.felixlf.gradingscale2.account.browser.FakeSignInPage
import de.felixlf.gradingscale2.entities.models.account.AccountSession
import de.felixlf.gradingscale2.secrets.EncryptedFileSecretStore
import de.felixlf.gradingscale2.secrets.FakeKeyProtector
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import java.net.URI
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** An account keeps only its email (#279): whatever name or picture the server has is removed. */
@Suppress("ktlint:standard:function-naming")
class RestAccountProfileTest {
    private val folder = createTempDirectory("account")
    private val server = FakeAuthServer()
    private val page = FakeSignInPage()

    @AfterTest
    fun tearDown() {
        folder.toFile().deleteRecursively()
    }

    private fun createSUT() = testAccountService(
        server = server,
        store = EncryptedFileSecretStore(folder.resolve("account.bin"), listOf(FakeKeyProtector())),
        browser = BrowserHandOff(URI("https://school.test/desktop-signin"), page, Dispatchers.IO),
    )

    private fun userFromGoogle() = server.addUser(TEACHER).also {
        it.displayName = "Jane Doe"
        it.photoUrl = "https://example.test/jane.png"
    }

    @Test
    fun a_google_sign_in_leaves_no_name_or_picture() = runBlocking<Unit> {
        withTimeout(60_000) {
            val user = userFromGoogle()
            val sut = createSUT()

            val result = async { sut.signInWithGoogle() }
            page.answer(page.awaitOpened(), server.issueRefreshToken(user))

            assertTrue(result.await().isRight())
            assertNull(user.displayName)
            assertNull(user.photoUrl)
        }
    }

    @Test
    fun a_password_sign_in_removes_what_an_earlier_google_sign_in_left() = runBlocking<Unit> {
        val user = userFromGoogle()

        assertTrue(createSUT().signIn(TEACHER, FakeAuthServer.PASSWORD).isRight())

        assertNull(user.displayName)
        assertNull(user.photoUrl)
    }

    @Test
    fun reload_removes_a_name_that_came_from_another_device() = runBlocking<Unit> {
        val user = server.addUser(TEACHER)
        val sut = createSUT()
        sut.signIn(TEACHER, FakeAuthServer.PASSWORD)
        user.displayName = "Jane Doe"

        assertTrue(sut.reload().isRight())

        assertNull(user.displayName)
    }

    @Test
    fun a_picture_without_a_name_is_removed_too() = runBlocking<Unit> {
        val user = server.addUser(TEACHER)
        user.photoUrl = "https://example.test/jane.png"

        createSUT().signIn(TEACHER, FakeAuthServer.PASSWORD)

        assertNull(user.photoUrl)
    }

    @Test
    fun reload_removes_the_name_before_it_renews_the_token() = runBlocking<Unit> {
        val user = server.addUser(TEACHER)
        val sut = createSUT()
        sut.signIn(TEACHER, FakeAuthServer.PASSWORD)
        user.displayName = "Jane Doe"

        sut.reload()

        assertEquals(listOf("update", "token"), server.methods.filter { it == "update" || it == "token" })
    }

    @Test
    fun a_failed_removal_does_not_stop_the_sign_in() = runBlocking<Unit> {
        val user = userFromGoogle()
        server.rejections["update"] = FakeAuthServer.Rejection(500, "INTERNAL")
        val sut = createSUT()

        assertTrue(sut.signIn(TEACHER, FakeAuthServer.PASSWORD).isRight())

        assertTrue(sut.session.value is AccountSession.SignedIn)
        assertEquals("Jane Doe", user.displayName)
    }

    @Test
    fun nothing_is_sent_for_a_user_without_name_or_picture() = runBlocking<Unit> {
        server.addUser(TEACHER)
        val sut = createSUT()

        sut.signIn(TEACHER, FakeAuthServer.PASSWORD)
        sut.reload()

        assertEquals(0, server.methods.count { it == "update" })
    }

    private companion object {
        const val TEACHER = "teacher@school.org"
    }
}
