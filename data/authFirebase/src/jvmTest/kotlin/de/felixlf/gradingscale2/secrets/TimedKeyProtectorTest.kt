package de.felixlf.gradingscale2.secrets

import java.util.concurrent.CountDownLatch
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds

class TimedKeyProtectorTest {
    private val neverOpens = CountDownLatch(1)

    @AfterTest
    fun tearDown() {
        neverOpens.countDown()
    }

    private class StubKeyProtector(private val answer: () -> Unit) : KeyProtector {
        override val protection = KeyProtection.MacosKeychain

        override fun load(): KeyLookup {
            answer()
            return KeyLookup.Found(byteArrayOf(1, 2, 3))
        }

        override fun save(key: ByteArray): Boolean {
            answer()
            return true
        }
    }

    @Test
    fun hangingCallIsUnavailable() {
        val protector = TimedKeyProtector(StubKeyProtector { neverOpens.await() }, timeout = 100.milliseconds)

        assertEquals(KeyLookup.Unavailable, protector.load())
        assertFalse(protector.save(ByteArray(SESSION_KEY_BYTES)))
    }

    @Test
    fun missingNativeLibraryIsUnavailable() {
        val protector = TimedKeyProtector(StubKeyProtector { throw UnsatisfiedLinkError("libsecret") })

        assertEquals(KeyLookup.Unavailable, protector.load())
        assertFalse(protector.save(ByteArray(SESSION_KEY_BYTES)))
    }

    @Test
    fun quickAnswersPassThrough() {
        val protector = TimedKeyProtector(StubKeyProtector {})

        assertContentEquals(byteArrayOf(1, 2, 3), assertIs<KeyLookup.Found>(protector.load()).key)
        assertTrue(protector.save(ByteArray(SESSION_KEY_BYTES)))
        assertEquals(KeyProtection.MacosKeychain, protector.protection)
    }
}
