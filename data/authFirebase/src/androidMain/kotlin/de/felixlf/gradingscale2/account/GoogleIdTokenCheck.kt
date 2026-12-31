package de.felixlf.gradingscale2.account

import arrow.core.Either
import arrow.core.raise.either
import arrow.core.raise.ensure
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.util.Base64

private const val JWT_PARTS = 3
private val issuers = setOf("https://accounts.google.com", "accounts.google.com")

/** Forbidden claims, not allowed ones: a new technical claim of Google must not lock everybody out. */
private val personalClaims = setOf("name", "given_name", "family_name", "picture", "profile")

/**
 * The owner's rule by construction (#279): a token which says more than the email never leaves the device. No signature
 * check: the token comes from Google's page over this attempt, and Firebase checks the signature. The same rule in
 * JavaScript is `isEmailOnlyToken`; both run the cases of `composeApp/web-tests/google-answers.json`.
 */
internal fun checkedIdToken(idToken: String, clientId: String, nonceHash: String): Either<SdkFailure, String> = either {
    val claims = claimsOf(idToken)
    ensure(claims != null && claims.isFor(clientId, nonceHash) && claims.keys.none(personalClaims::contains)) {
        SdkFailure("google-token-refused")
    }
    idToken
}

private fun JsonObject.isFor(clientId: String, nonceHash: String): Boolean =
    text("iss") in issuers && text("aud") == clientId && text("nonce") == nonceHash

private fun JsonObject.text(claim: String): String? = (get(claim) as? JsonPrimitive)?.takeIf { it.isString }?.content

private fun claimsOf(idToken: String): JsonObject? {
    val parts = idToken.split('.')
    if (parts.size != JWT_PARTS) return null
    return Either.catch {
        val json = Base64.getUrlDecoder().decode(parts[1]).decodeToString(throwOnInvalidSequence = true)
        Json.parseToJsonElement(json) as? JsonObject
    }.getOrNull()
}
