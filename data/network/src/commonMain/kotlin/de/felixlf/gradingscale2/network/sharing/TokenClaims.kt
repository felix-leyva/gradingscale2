package de.felixlf.gradingscale2.network.sharing

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlin.io.encoding.Base64

/**
 * The claims of an ID token which the sharing rules test. Read without checking the signature: the server does that, and
 * here they only decide which request to build.
 */
internal class TokenClaims(
    val uid: String,
    val provider: String,
    val isEmailVerified: Boolean,
) {
    companion object {
        private val encoding = Base64.UrlSafe.withPadding(Base64.PaddingOption.ABSENT_OPTIONAL)

        fun parse(token: String): TokenClaims? {
            val claims = payload(token) ?: return null
            val firebase = claims["firebase"] as? JsonObject ?: return null
            return TokenClaims(
                uid = claims.text("user_id") ?: claims.text("sub") ?: return null,
                provider = firebase.text("sign_in_provider") ?: return null,
                isEmailVerified = (claims["email_verified"] as? JsonPrimitive)?.booleanOrNull == true,
            )
        }

        private fun payload(token: String): JsonObject? = try {
            token.split('.').getOrNull(1)?.let { Json.parseToJsonElement(encoding.decode(it).decodeToString()) as? JsonObject }
        } catch (_: IllegalArgumentException) {
            // Not base64, or (SerializationException) not JSON.
            null
        }

        private fun JsonObject.text(key: String): String? =
            (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.content?.takeIf { it.isNotEmpty() }
    }
}
