package de.felixlf.gradingscale2

import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseNetworkException
import de.felixlf.gradingscale2.secrets.EncryptedFileSecretStore
import de.felixlf.gradingscale2.secrets.OwnerOnlyFileKeyProtector
import dev.gitlive.firebase.Firebase
import dev.gitlive.firebase.FirebaseOptions
import dev.gitlive.firebase.auth.FirebaseAuth
import dev.gitlive.firebase.auth.auth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlin.io.path.createTempDirectory
import kotlin.io.path.readBytes
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** The real Firebase SDK against a local fake; every "start" gets new objects on the same folder. */
class DesktopSessionRestartTest {
    private val options =
        FirebaseOptions(projectId = "test-project", applicationId = "1:1234567890:android:abcdef", apiKey = "test-api-key")
    private val folder = createTempDirectory("session-restart")
    private val servers = mutableListOf<FakeIdentityServer>()

    @AfterTest
    fun tearDown() {
        servers.forEach(FakeIdentityServer::stop)
        FirebaseApp.clearInstancesForTest()
        folder.toFile().deleteRecursively()
    }

    private fun server(expiresInSeconds: Int = 3600) = FakeIdentityServer("test-project", expiresInSeconds).also(servers::add)

    private fun secretStore() = EncryptedFileSecretStore(
        folder.resolve("session.bin"),
        listOf(OwnerOnlyFileKeyProtector(folder.resolve("session.key"))),
    )

    private fun startApp(server: FakeIdentityServer): FirebaseAuth {
        FirebaseApp.clearInstancesForTest()
        initializeDesktopFirebase(options, SessionFirebasePlatform(secretStore()))
        return Firebase.auth.apply { useEmulator("127.0.0.1", server.port) }
    }

    @Test
    fun restart_keeps_anonymous_uid() = runBlocking {
        val server = server()
        val uid = assertNotNull(startApp(server).signInAnonymously().user?.uid)

        val restarted = startApp(server)

        assertEquals(uid, restarted.currentUser?.uid)
        val tokenScope = CoroutineScope(Job())
        val tokens = AuthTokenProviderImpl(auth = restarted, scope = tokenScope).getTokenFlow()
        withTimeout(10_000) { tokens.filterNotNull().first() }
        tokenScope.cancel()
        assertEquals(1, server.signUps)
        val onDisk = folder.resolve("session.bin").readBytes().decodeToString()
        assertFalse(uid in onDisk)
        assertFalse("first-refresh-token" in onDisk)
    }

    @Test
    fun expired_token_offline_keeps_session() = runBlocking {
        val online = server(expiresInSeconds = 0)
        val uid = assertNotNull(startApp(online).signInAnonymously().user?.uid)
        online.stop()

        val offline = assertNotNull(startApp(online).currentUser)
        assertFailsWith<FirebaseNetworkException> { offline.getIdToken(false) }
        assertEquals(uid, offline.uid)

        val reconnected = server()
        val user = assertNotNull(startApp(reconnected).currentUser)
        assertEquals(uid, user.uid)
        assertNotNull(user.getIdToken(false))

        assertEquals(uid, startApp(reconnected).currentUser?.uid)
        val persisted = secretStore().read("com.google.firebase.auth.FIREBASE_USER").getOrNull()
        assertTrue("second-refresh-token" in persisted.orEmpty())
        assertEquals(0, reconnected.signUps)
    }
}
