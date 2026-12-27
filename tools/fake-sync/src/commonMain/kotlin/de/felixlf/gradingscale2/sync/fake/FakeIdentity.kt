package de.felixlf.gradingscale2.sync.fake

import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlin.io.encoding.Base64

/**
 * Who an ID token says the caller is, and whether the rules let that session sync: not anonymous, and an email account
 * only with a confirmed address. Like the emulator, the signature is not checked.
 */
internal class FakeIdentity(val uid: String, val maySync: Boolean) {
    companion object {
        private val encoding = Base64.UrlSafe.withPadding(Base64.PaddingOption.ABSENT_OPTIONAL)

        fun of(idToken: String?): FakeIdentity? {
            val payload = idToken?.split('.')?.getOrNull(1) ?: return null
            val claims = try {
                Json.parseToJsonElement(encoding.decode(payload).decodeToString()) as? JsonObject
            } catch (_: SerializationException) {
                null
            } catch (_: IllegalArgumentException) {
                null
            } ?: return null
            val uid = (claims["sub"] as? JsonPrimitive)?.content ?: return null
            val provider = ((claims["firebase"] as? JsonObject)?.get("sign_in_provider") as? JsonPrimitive)?.content
            return FakeIdentity(uid, maySync = maySync(provider, claims["email_verified"]))
        }

        private fun maySync(provider: String?, emailVerified: JsonElement?): Boolean = when (provider) {
            "anonymous" -> false
            "password" -> FakeValues.isTrue(emailVerified)
            else -> true
        }
    }
}
