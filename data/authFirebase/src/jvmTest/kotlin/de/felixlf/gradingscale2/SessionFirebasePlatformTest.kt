package de.felixlf.gradingscale2

import de.felixlf.gradingscale2.secrets.SecretStoreError
import io.github.aakira.napier.Napier
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SessionFirebasePlatformTest {
    private val sessionKey = "com.google.firebase.auth.FIREBASE_USER"
    private val logs = RecordingAntilog()

    @BeforeTest
    fun setUp() {
        Napier.base(logs)
    }

    @AfterTest
    fun tearDown() {
        Napier.takeLogarithm(logs)
    }

    @Test
    fun onlyTheSignedInUserReachesTheSecretStore() {
        val secrets = FakeSecretStore()
        val platform = SessionFirebasePlatform(secrets)

        platform.store("fire-global", "heartbeat")
        platform.store("last-used-date", "today")
        platform.store(sessionKey, "default-user")
        platform.store("$sessionKey[second]", "named-user")

        assertEquals(mapOf(sessionKey to "default-user", "$sessionKey[second]" to "named-user"), secrets.values.toMap())
        assertEquals("heartbeat", platform.retrieve("fire-global"))
        assertEquals("default-user", platform.retrieve(sessionKey))

        platform.clear(sessionKey)
        platform.clear("fire-global")

        assertNull(platform.retrieve(sessionKey))
        assertNull(platform.retrieve("fire-global"))
        assertEquals("named-user", platform.retrieve("$sessionKey[second]"))
    }

    @Test
    fun failingStoreNeverThrowsAndNeverLogsTheValue() {
        val failingStores = listOf(
            FakeSecretStore(failure = SecretStoreError.ProtectionUnavailable),
            FakeSecretStore(failure = SecretStoreError.WriteFailed(IllegalStateException("token-value"))),
            FakeSecretStore(crash = IllegalStateException("token-value")),
        )

        failingStores.forEach { secrets ->
            val platform = SessionFirebasePlatform(secrets)
            platform.store(sessionKey, "token-value")
            assertNull(platform.retrieve(sessionKey))
            platform.clear(sessionKey)
        }

        assertTrue(logs.lines.isNotEmpty())
        assertTrue(logs.lines.none { "token-value" in it }, "Value in logs: ${logs.lines}")
    }

    @Test
    fun handlesConcurrentStoreRetrieveAndClearSafely() {
        val platform = SessionFirebasePlatform(FakeSecretStore())
        val executor = Executors.newFixedThreadPool(8)

        try {
            val tasks = (0 until 8).map { thread ->
                executor.submit {
                    repeat(200) { iteration ->
                        listOf("key-$thread-$iteration", "$sessionKey[$thread-$iteration]").forEach { key ->
                            platform.store(key, "value-$iteration")
                            assertEquals("value-$iteration", platform.retrieve(key))
                            if (iteration % 2 == 0) {
                                platform.clear(key)
                                assertNull(platform.retrieve(key))
                            }
                        }
                    }
                }
            }
            tasks.forEach { it.get(10, TimeUnit.SECONDS) }
        } finally {
            executor.shutdownNow()
        }
    }
}
