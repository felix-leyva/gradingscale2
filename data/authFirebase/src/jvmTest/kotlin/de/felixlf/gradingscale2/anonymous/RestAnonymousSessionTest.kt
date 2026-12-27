package de.felixlf.gradingscale2.anonymous

import de.felixlf.gradingscale2.account.FakeAuthServer
import de.felixlf.gradingscale2.secrets.EncryptedFileSecretStore
import de.felixlf.gradingscale2.secrets.FakeKeyProtector
import de.felixlf.gradingscale2.secrets.KeyLookup
import de.felixlf.gradingscale2.secrets.KeyProtector
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlin.io.path.createTempDirectory
import kotlin.io.path.readBytes
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Every "start" gets new objects on the same folder. */
@Suppress("ktlint:standard:function-naming")
class RestAnonymousSessionTest {
    private val folder = createTempDirectory("anonymous-session")
    private val sessionFile = folder.resolve("session.bin")
    private val keychain = FakeKeyProtector()
    private var server = FakeAuthServer()

    @AfterTest
    fun tearDown() {
        folder.toFile().deleteRecursively()
    }

    private fun store(protector: KeyProtector = keychain) = EncryptedFileSecretStore(sessionFile, listOf(protector))

    private fun start(protector: KeyProtector = keychain) = AnonymousApp(server, store(protector))

    private fun stored() = AnonymousVault(store()).read()

    private val signUps: Int get() = server.methods.count { it == "signUp" }

    @Test
    fun restart_keeps_anonymous_uid() = runBlocking<Unit> {
        start().firstToken()
        val uid = checkNotNull(stored()).uid
        val firstRefreshToken = checkNotNull(stored()).refreshToken

        assertEquals(uid, server.uidOf(start().firstToken()))
        val rotated = checkNotNull(stored()).refreshToken
        assertNotEquals(firstRefreshToken, rotated)
        assertEquals(uid, server.uidOf(start().firstToken()))

        assertEquals(rotated, server.fieldsOf(server.requests.last())["refresh_token"])
        assertEquals(1, signUps)
        val onDisk = sessionFile.readBytes().decodeToString()
        listOf(uid, "refresh-token").forEach { assertFalse(it in onDisk, it) }
    }

    @Test
    fun transient_failure_never_replaces() = runBlocking<Unit> {
        val sut = start()
        val token = sut.firstToken()
        val uid = checkNotNull(server.uidOf(token))
        val bytes = sessionFile.readBytes()
        val failures = mapOf<String, () -> Unit>(
            "offline" to { server.isOffline = true },
            "429" to { server.refreshRejections[uid] = FakeAuthServer.Rejection(429, "TOKEN_EXPIRED") },
            "500" to { server.refreshRejections[uid] = FakeAuthServer.Rejection(500, "USER_NOT_FOUND") },
            "not json" to { server.isGarbled = true },
            "other project" to { server.refreshRejections[uid] = FakeAuthServer.Rejection(400, "PROJECT_NUMBER_MISMATCH") },
        )

        failures.forEach { (case, fail) ->
            fail()
            assertTrue(sut.provider.refreshToken().isFailure, case)
            sut.settle()
            assertEquals(token, sut.token, case)
            assertContentEquals(bytes, sessionFile.readBytes(), case)
            assertEquals(1, signUps, case)
            server.isOffline = false
            server.isGarbled = false
            server.refreshRejections.clear()
        }

        assertEquals(uid, server.uidOf(sut.provider.refreshToken().getOrThrow()))
        assertEquals(1, signUps)
    }

    @Test
    fun rejected_token_signs_up_once() = runBlocking<Unit> {
        listOf("TOKEN_EXPIRED", "USER_NOT_FOUND", "USER_DISABLED", "INVALID_REFRESH_TOKEN").forEach { code ->
            server = FakeAuthServer()
            store().erase()
            val sut = start()
            val old = checkNotNull(server.uidOf(sut.firstToken()))
            server.refreshRejections[old] = FakeAuthServer.Rejection(400, "$code : rejected")

            assertTrue(sut.provider.refreshToken().isFailure, code)
            sut.settle()

            val renewed = checkNotNull(server.uidOf(checkNotNull(sut.token) { code }))
            assertNotEquals(old, renewed, code)
            assertEquals(renewed, stored()?.uid, code)
            assertEquals(2, signUps, code)
        }
    }

    @Test
    fun concurrent_refreshes_of_a_rejected_token_sign_up_once() = runBlocking<Unit> {
        val sut = start()
        val old = checkNotNull(server.uidOf(sut.firstToken()))
        server.refreshRejections[old] = FakeAuthServer.Rejection(400, "TOKEN_EXPIRED")

        val results = List(2) { async { sut.provider.refreshToken() } }.awaitAll()
        sut.settle()

        val renewed = results.mapNotNull { it.getOrNull() }.map(server::uidOf)
        assertEquals(listOf(stored()?.uid), renewed)
        assertNotEquals(old, stored()?.uid)
        assertEquals(stored()?.uid, server.uidOf(checkNotNull(sut.token)))
        assertEquals(2, signUps)
    }

    @Test
    fun two_rejections_of_one_user_ask_the_server_once() = runBlocking<Unit> {
        val sut = start()
        sut.auth.signInAnonymously()
        val user = checkNotNull(sut.auth.currentUser)
        server.refreshRejections[user.uid] = FakeAuthServer.Rejection(400, "USER_NOT_FOUND")

        val results = List(2) { async { runCatching { user.getIdToken(forceRefresh = true) } } }.awaitAll()

        assertTrue(results.all { it.isFailure })
        assertEquals(1, server.methods.count { it == "token" })
        assertNull(sut.auth.currentUser)
        assertNull(stored())
    }

    @Test
    fun rejected_token_is_cleared_when_the_new_sign_up_fails() = runBlocking<Unit> {
        val sut = start()
        val old = checkNotNull(server.uidOf(sut.firstToken()))
        server.refreshRejections[old] = FakeAuthServer.Rejection(400, "USER_DISABLED")
        server.rejections["signUp"] = FakeAuthServer.Rejection(500, "BACKEND_ERROR")

        assertTrue(sut.provider.refreshToken().isFailure)
        sut.settle()

        assertNull(sut.token)
        assertNull(stored())
    }

    @Test
    fun cancelled_refresh_leaves_file_and_memory_agreeing() = runBlocking<Unit> {
        val sut = start()
        val uid = checkNotNull(server.uidOf(sut.firstToken()))
        val hold = FakeAuthServer.Hold().also { server.holds["token"] = it }
        val cancelled = launch { sut.provider.refreshToken() }
        withTimeout(10_000) { hold.arrived.await() }

        cancelled.cancelAndJoin()
        hold.release.complete(Unit)

        assertEquals(uid, server.uidOf(sut.provider.refreshToken().getOrThrow()))
        val saved = checkNotNull(stored()).refreshToken
        assertTrue(sut.provider.refreshToken().isSuccess)
        assertEquals(saved, server.fieldsOf(server.requests.last())["refresh_token"])
        assertEquals(1, signUps)
    }

    @Test
    fun locked_store_leaves_the_file() = runBlocking<Unit> {
        start().firstToken()
        val uid = checkNotNull(stored()).uid
        val bytes = sessionFile.readBytes()

        val locked = start(FakeKeyProtector(key = keychain.key, scripted = arrayOf(KeyLookup.Unavailable)))

        assertNotEquals(uid, server.uidOf(locked.firstToken()))
        assertTrue(locked.provider.refreshToken().isSuccess)
        assertContentEquals(bytes, sessionFile.readBytes())
        assertEquals(uid, server.uidOf(start().firstToken()))
        assertEquals(2, signUps)
    }

    @Test
    fun an_unreadable_entry_is_replaced_by_the_next_sign_up() = runBlocking<Unit> {
        store().write("anonymous", """{"uid":"uid-9"}""")

        val uid = server.uidOf(start().firstToken())

        assertEquals(uid, stored()?.uid)
        assertEquals(1, signUps)
    }
}
