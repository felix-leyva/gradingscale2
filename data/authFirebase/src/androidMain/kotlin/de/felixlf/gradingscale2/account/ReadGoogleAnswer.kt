package de.felixlf.gradingscale2.account

import arrow.core.Either
import java.net.URLDecoder

/** Null for anything which is not an answer of Google. [answer] is the text behind the "#" or "?" of an address. */
internal fun readGoogleAnswer(answer: String): GoogleAnswer? {
    val parameters = answer.removePrefix("#").split('&').map { it.substringBefore('=') to it.substringAfter('=', "") }

    fun valueOf(name: String): String? = parameters.firstOrNull { it.first == name }?.second?.let(::decoded)?.ifEmpty { null }

    val state = valueOf("state") ?: return null
    // Google says no, whatever else it says.
    valueOf("error")?.let { return GoogleAnswer.Refused(state, it) }
    return valueOf("id_token")?.let { GoogleAnswer.Token(state, it) }
}

/** Null if it was not encoded: any app can write such an address. */
private fun decoded(value: String): String? = Either.catch { URLDecoder.decode(value, "UTF-8") }.getOrNull()
