package de.felixlf.gradingscale2.secrets

import arrow.core.Either
import java.security.SecureRandom

internal const val SESSION_KEY_BYTES = 32

internal fun newSessionKey(): ByteArray = ByteArray(SESSION_KEY_BYTES).also(SecureRandom()::nextBytes)

/** For keychains which only hold text. Null when the text is not a whole key. */
internal fun String.sessionKeyFromHex(): ByteArray? =
    Either.catch { trim().hexToByteArray() }.getOrNull()?.takeIf { it.size == SESSION_KEY_BYTES }
