package de.felixlf.gradingscale2.account.browser

import java.nio.ByteBuffer
import java.security.MessageDigest

/**
 * The four digits which the app and the sign-in page both show, as `47 82`. Computed on both sides from what the address
 * carries (`desktop-signin-request.js` does the same), so it is never sent. It is no secret: it lets the teacher see
 * that the page belongs to this app.
 */
internal fun handOffCode(publicKey: String, state: String): String {
    val digest = MessageDigest.getInstance("SHA-256").digest("$publicKey.$state".encodeToByteArray())
    val number = ByteBuffer.wrap(digest).int.toUInt() % 10_000u
    return number.toString().padStart(4, '0').chunked(2).joinToString(" ")
}
