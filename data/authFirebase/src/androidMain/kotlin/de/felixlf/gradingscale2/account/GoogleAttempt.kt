package de.felixlf.gradingscale2.account

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64

/**
 * One question to Google. Lives only in memory: whoever reads the browser's address cannot answer without [state]. Not a
 * data class, whose text would quote both. A return page sends only an answer with the start of [state] to an app.
 */
internal class GoogleAttempt(
    val state: String = "app.${randomText()}",
    /** Firebase gets it, Google only its hash. So a token of another attempt is of no use here. */
    val rawNonce: String = randomText(),
) {
    /** SHA-256 in small hexadecimal digits, the form in which Firebase documents it. */
    val nonceHash: String = MessageDigest.getInstance("SHA-256").digest(rawNonce.encodeToByteArray()).toHexString()
}

private const val RANDOM_BYTES = 32

private fun randomText(): String =
    Base64.getUrlEncoder().withoutPadding().encodeToString(ByteArray(RANDOM_BYTES).also(SecureRandom()::nextBytes))
