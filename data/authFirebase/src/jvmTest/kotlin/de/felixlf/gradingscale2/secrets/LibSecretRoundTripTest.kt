package de.felixlf.gradingscale2.secrets

import arrow.core.right
import com.sun.jna.Library
import com.sun.jna.Native
import org.junit.Assume.assumeTrue
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/**
 * Runs the JNA binding against a real Secret Service. Opt-in: headless CI has no keyring, and the test
 * **replaces the keyring daemon with a locked one**, so only run it in a throwaway session
 * (libsecret-1-0, gnome-keyring, dbus):
 * ```
 * export GRADINGSCALE_THROWAWAY_KEYRING=1 XDG_DATA_HOME="$(mktemp -d)"
 * dbus-run-session -- sh -c 'echo test | gnome-keyring-daemon --unlock --components=secrets;
 *   ./gradlew --no-daemon :data:authFirebase:jvmTest --rerun --tests "*LibSecretRoundTripTest"'
 * ```
 */
@Suppress("ktlint:standard:function-naming")
class LibSecretRoundTripTest {
    @Test
    fun storesAndFindsAKeyInTheRealSecretService() {
        assumeTrue(System.getenv("GRADINGSCALE_THROWAWAY_KEYRING") == "1")
        val application = "de.felixlf.gradingscale2.test.${UUID.randomUUID()}"
        val api = LibSecretApi(application, account = "session-key")
        val accountProtector = SecretServiceKeyProtector(LibSecretApi(application, account = "account-key"))
        val protector = SecretServiceKeyProtector(api)
        val key = newSessionKey()

        assertEquals(null.right(), api.lookup())
        assertEquals(false.right(), api.search())
        assertEquals(KeyLookup.Missing, protector.load())

        assertTrue(protector.save(key))

        assertEquals(true.right(), api.search())
        assertContentEquals(key, assertIs<KeyLookup.Found>(protector.load()).key)

        val accountKey = newSessionKey()
        assertEquals(KeyLookup.Missing, accountProtector.load())
        assertTrue(accountProtector.save(accountKey))
        assertContentEquals(accountKey, assertIs<KeyLookup.Found>(accountProtector.load()).key)
        assertContentEquals(key, assertIs<KeyLookup.Found>(protector.load()).key)

        val restarted = restartKeyringLocked()
        try {
            assertEquals(true.right(), api.search())
            assertEquals(KeyLookup.Unavailable, TimedKeyProtector(protector).load())
        } finally {
            restarted.destroy()
        }
    }

    /** As after a login which did not unlock it: a new daemon reads the keyring from disk and has no password. */
    private fun restartKeyringLocked(): Process {
        val daemon = ProcessBuilder("gnome-keyring-daemon", "--replace", "--foreground", "--components=secrets")
            .redirectOutput(ProcessBuilder.Redirect.DISCARD)
            .redirectError(ProcessBuilder.Redirect.DISCARD)
            .start()
        Thread.sleep(DAEMON_START_MILLIS)
        // libsecret caches its connection per process; a newly started app would not have one.
        Native.load("libsecret-1.so.0", Connection::class.java).secret_service_disconnect()
        return daemon
    }

    internal interface Connection : Library {
        fun secret_service_disconnect()
    }

    private companion object {
        const val DAEMON_START_MILLIS = 2_000L
    }
}
