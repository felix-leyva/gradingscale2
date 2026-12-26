package de.felixlf.gradingscale2.secrets

import kotlin.io.path.createDirectory
import kotlin.io.path.createTempDirectory
import kotlin.io.path.readBytes
import kotlin.io.path.writeBytes
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class DpapiKeyProtectorTest {
    private val folder = createTempDirectory("dpapi")
    private val blobFile = folder.resolve("session.dpapi")
    private val key = ByteArray(SESSION_KEY_BYTES) { it.toByte() }

    @AfterTest
    fun tearDown() {
        folder.toFile().deleteRecursively()
    }

    /** "Wraps" by marking and inverting; anything without the mark is rejected. */
    private class FakeDpapi(private val rejects: Boolean = false) : DpapiApi {
        override fun protect(data: ByteArray): ByteArray = byteArrayOf(MARK) + inverted(data)

        override fun unprotect(blob: ByteArray): ByteArray? =
            if (rejects || blob.firstOrNull() != MARK) null else inverted(blob.copyOfRange(1, blob.size))

        private fun inverted(data: ByteArray) = ByteArray(data.size) { (data[it].toInt() xor 0xff).toByte() }

        private companion object {
            const val MARK: Byte = 42
        }
    }

    @Test
    fun noBlobIsMissing() {
        assertEquals(KeyLookup.Missing, DpapiKeyProtector(blobFile, FakeDpapi()).load())
    }

    @Test
    fun savedKeyIsWrappedOnDiskAndFoundAgain() {
        assertTrue(DpapiKeyProtector(blobFile, FakeDpapi()).save(key))

        assertFalse(blobFile.readBytes().contentEquals(key))
        assertContentEquals(key, assertIs<KeyLookup.Found>(DpapiKeyProtector(blobFile, FakeDpapi()).load()).key)
    }

    @Test
    fun rejectedBlobIsMissing() {
        blobFile.writeBytes(byteArrayOf(1, 2, 3))

        assertEquals(KeyLookup.Missing, DpapiKeyProtector(blobFile, FakeDpapi()).load())
    }

    @Test
    fun unreadableBlobIsUnavailable() {
        blobFile.createDirectory()

        assertEquals(KeyLookup.Unavailable, DpapiKeyProtector(blobFile, FakeDpapi()).load())
        assertFalse(DpapiKeyProtector(blobFile, FakeDpapi()).save(key))
    }

    @Test
    fun saveFailsWhenTheBlobDoesNotUnwrap() {
        assertFalse(DpapiKeyProtector(blobFile, FakeDpapi(rejects = true)).save(key))
    }
}
