package de.felixlf.gradingscale2.account.browser

import arrow.core.Either
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.MessageDigest
import java.security.SecureRandom
import java.security.spec.MGF1ParameterSpec
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.OAEPParameterSpec
import javax.crypto.spec.PSource
import javax.crypto.spec.SecretKeySpec

/**
 * The secrets of one sign-in attempt: the [state] which an answer has to name and the key which opens its token. A refresh
 * token is too long for RSA alone, so the page sends an AES key which only we can unwrap.
 */
internal class HandOffKey(private val keys: KeyPair, val state: String) {
    val publicKey: String = base64Url(keys.public.encoded)

    val code: String = handOffCode(publicKey, state)

    /** Compares in constant time. */
    fun isState(other: String): Boolean = MessageDigest.isEqual(state.encodeToByteArray(), other.encodeToByteArray())

    /** Left for anything which this attempt's page cannot have made. */
    fun open(wrappedKey: String, iv: String, data: String): Either<Throwable, String> = Either.catch {
        val aesKey = unwrap(decode(wrappedKey))
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(aesKey, "AES"), GCMParameterSpec(TAG_BITS, decode(iv)))
        // Binds the token to this attempt: data made for another state does not open.
        cipher.updateAAD(state.encodeToByteArray())
        cipher.doFinal(decode(data)).decodeToString()
    }

    private fun unwrap(wrappedKey: ByteArray): ByteArray {
        val cipher = Cipher.getInstance("RSA/ECB/OAEPPadding")
        // Spelled out because Java's default for MGF1 is SHA-1, and WebCrypto uses SHA-256 for both.
        val oaep = OAEPParameterSpec("SHA-256", "MGF1", MGF1ParameterSpec.SHA256, PSource.PSpecified.DEFAULT)
        cipher.init(Cipher.DECRYPT_MODE, keys.private, oaep)
        return cipher.doFinal(wrappedKey)
    }

    private fun decode(text: String): ByteArray = Base64.getUrlDecoder().decode(text)

    companion object {
        private const val RSA_BITS = 2048
        private const val STATE_BYTES = 32
        private const val TAG_BITS = 128

        /** Takes a moment: not for the UI thread. */
        fun create(random: SecureRandom): HandOffKey {
            val generator = KeyPairGenerator.getInstance("RSA").apply { initialize(RSA_BITS, random) }
            val state = ByteArray(STATE_BYTES).also(random::nextBytes)
            return HandOffKey(generator.generateKeyPair(), base64Url(state))
        }

        private fun base64Url(bytes: ByteArray): String = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
    }
}
