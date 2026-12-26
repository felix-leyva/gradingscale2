package de.felixlf.gradingscale2.account

import de.felixlf.gradingscale2.entities.models.account.AccountSession
import de.felixlf.gradingscale2.secrets.EncryptedFileSecretStore
import de.felixlf.gradingscale2.secrets.FakeKeyProtector
import de.felixlf.gradingscale2.secrets.KeyLookup
import de.felixlf.gradingscale2.secrets.KeyProtector
import de.felixlf.gradingscale2.secrets.newSessionKey
import kotlinx.coroutines.runBlocking
import kotlin.io.path.createTempDirectory
import kotlin.io.path.exists
import kotlin.io.path.listDirectoryEntries
import kotlin.io.path.readBytes
import kotlin.io.path.writeBytes
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs

/** Every "start" gets a new service and store on the same folder. */
@Suppress("ktlint:standard:function-naming")
class AccountRestartTest {
    private val folder = createTempDirectory("account-restart")
    private val accountFile = folder.resolve("account.bin")
    private val server = FakeAuthServer().apply {
        addUser(TEACHER)
        addUser(COLLEAGUE)
    }
    private val keychain = FakeKeyProtector()

    @AfterTest
    fun tearDown() {
        folder.toFile().deleteRecursively()
    }

    private fun start(vararg protectors: KeyProtector = arrayOf(keychain)) =
        testAccountService(server, EncryptedFileSecretStore(accountFile, protectors.toList()))

    private suspend fun RestAccountService.signInAs(email: String) = signIn(email, FakeAuthServer.PASSWORD)

    private fun locked() = FakeKeyProtector(key = keychain.key, scripted = arrayOf(KeyLookup.Unavailable, KeyLookup.Unavailable))

    @Test
    fun session_survives_restart() = runBlocking<Unit> {
        start().signInAs(TEACHER)
        val requests = server.requests.size

        val restarted = start()

        val session = assertIs<AccountSession.SignedIn>(restarted.session.value)
        assertEquals("uid-1", session.account.uid)
        assertEquals(true, session.survivesRestart)
        assertEquals(requests, server.requests.size)
        assertEquals("uid-1", restarted.idToken().getOrNull()?.uid)
        val onDisk = accountFile.readBytes().decodeToString()
        listOf("refresh-token", TEACHER, FakeAuthServer.PASSWORD, "uid-1").forEach { assertFalse(it in onDisk, it) }
    }

    @Test
    fun without_a_keychain_the_session_lasts_one_run() = runBlocking<Unit> {
        val sut = start(*emptyArray())

        sut.signInAs(TEACHER)

        assertEquals(false, assertIs<AccountSession.SignedIn>(sut.session.value).survivesRestart)
        assertEquals("uid-1", sut.idToken(forceRefresh = true).getOrNull()?.uid)
        assertEquals(AccountSession.SignedOut, start(*emptyArray()).session.value)
        assertEquals(emptyList(), folder.listDirectoryEntries())
    }

    @Test
    fun an_account_file_which_cannot_be_opened_is_not_signed_out() = runBlocking<Unit> {
        start().signInAs(TEACHER)
        val stored = accountFile.readBytes()
        val unopenable = mapOf(
            "locked" to locked(),
            "wrong key" to FakeKeyProtector(key = newSessionKey()),
            "missing key" to FakeKeyProtector(),
        )

        unopenable.forEach { (case, protector) ->
            assertEquals(AccountSession.SignInExpired(null), start(protector).session.value, case)
            assertContentEquals(stored, accountFile.readBytes(), case)
        }
        val corrupt = ByteArray(64) { it.toByte() }
        accountFile.writeBytes(corrupt)
        assertEquals(AccountSession.SignInExpired(null), start().session.value)
        assertContentEquals(corrupt, accountFile.readBytes())
    }

    @Test
    fun sign_out_deletes_a_locked_account_file() = runBlocking<Unit> {
        start().signInAs(TEACHER)

        start(locked()).signOut()

        assertFalse(accountFile.exists())
        assertEquals(AccountSession.SignedOut, start().session.value)
    }

    @Test
    fun signing_in_over_a_locked_file_never_restores_the_previous_account() = runBlocking<Unit> {
        start().signInAs(TEACHER)
        val sut = start(locked())

        sut.signInAs(COLLEAGUE)

        assertEquals("uid-2", sut.idToken().getOrNull()?.uid)
        assertEquals(false, assertIs<AccountSession.SignedIn>(sut.session.value).survivesRestart)
        assertEquals(AccountSession.SignedOut, start().session.value)
    }

    private companion object {
        const val TEACHER = "teacher@school.test"
        const val COLLEAGUE = "colleague@school.test"
    }
}
