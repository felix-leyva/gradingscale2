package de.felixlf.gradingscale2.secrets

import java.security.SecureRandom
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * AES-256-GCM file layout: "GSS1", protection id, IV (new per write), ciphertext with its tag.
 * The header is authenticated too.
 */
internal object SessionFileCodec {
    private val magic = "GSS1".encodeToByteArray()
    private val headerBytes = magic.size + 1
    private const val IV_BYTES = 12
    private const val TAG_BITS = 128
    private val random = SecureRandom()

    /** Null when the bytes are not a session file: foreign, truncated or an unknown protection id. */
    fun protectionOf(file: ByteArray): KeyProtection? {
        if (file.size < headerBytes + IV_BYTES + TAG_BITS / Byte.SIZE_BITS) return null
        if (!file.copyOf(magic.size).contentEquals(magic)) return null
        return KeyProtection.entries.firstOrNull { it.id == file[magic.size] }
    }

    fun encrypt(protection: KeyProtection, key: ByteArray, plain: ByteArray): ByteArray {
        val header = magic + protection.id
        val iv = ByteArray(IV_BYTES).also(random::nextBytes)
        return header + iv + cipher(Cipher.ENCRYPT_MODE, key, iv, header).doFinal(plain)
    }

    /** Null when the tag does not match: altered bytes or another key. Call only after [protectionOf]. */
    fun decrypt(file: ByteArray, key: ByteArray): ByteArray? {
        val iv = file.copyOfRange(headerBytes, headerBytes + IV_BYTES)
        val cipher = cipher(Cipher.DECRYPT_MODE, key, iv, file.copyOf(headerBytes))
        val encryptedFrom = headerBytes + IV_BYTES
        return try {
            cipher.doFinal(file, encryptedFrom, file.size - encryptedFrom)
        } catch (_: AEADBadTagException) {
            null
        }
    }

    private fun cipher(mode: Int, key: ByteArray, iv: ByteArray, header: ByteArray): Cipher =
        Cipher.getInstance("AES/GCM/NoPadding").apply {
            init(mode, SecretKeySpec(key, "AES"), GCMParameterSpec(TAG_BITS, iv))
            updateAAD(header)
        }
}
