package de.felixlf.gradingscale2.account

import arrow.core.Either
import arrow.core.flatMap
import arrow.core.left
import arrow.core.right
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import java.io.IOException

/**
 * Android's `unlink("password")` asks the server to delete the account's email along with the password (auth 24.2.0
 * sends `deleteAttribute` EMAIL and PASSWORD), so this is the request that the web SDK and desktop send instead.
 * Never logs: the request carries a token and an answer could quote it.
 */
internal class RemovePasswordRequest(
    private val apiKey: String,
    emulator: AuthEmulator?,
    /** A seam, because the tests have no network. */
    private val post: suspend (url: String, body: String) -> HttpAnswer,
) {
    /** The emulator serves every Google API below its own address, with the host of that API as the first segment. */
    private val server: String = emulator?.let { "http://${it.host}:${it.port}/" } ?: "https://"

    suspend operator fun invoke(idToken: String): Either<SdkFailure, Unit> {
        val body = buildJsonObject {
            put("idToken", idToken)
            putJsonArray("deleteProvider") { add(PASSWORD_PROVIDER) }
        }
        return Either.catch { post("$server$ADDRESS?key=$apiKey", body.toString()) }
            .mapLeft { SdkFailure(if (it is IOException) "network-request-failed" else "unknown") }
            .flatMap { if (it.status in SUCCESS) Unit.right() else failureOf(it).left() }
    }

    /** A 429 or 5xx says nothing about the account, whatever its body claims. */
    private fun failureOf(answer: HttpAnswer): SdkFailure = when {
        answer.status == TOO_MANY_REQUESTS -> SdkFailure("too-many-requests")
        answer.status !in CLIENT_ERRORS -> SdkFailure("http-${answer.status}")
        else -> SdkFailureCodes.failure(codeOf(answer.body) ?: "http-${answer.status}")
    }

    /** The message is the code, sometimes followed by ` : text`, which is dropped. */
    private fun codeOf(body: String): String? = Either.catch {
        Json.parseToJsonElement(body).jsonObject.getValue("error").jsonObject.getValue("message").jsonPrimitive.content
    }.getOrNull()?.substringBefore(':')?.trim()?.takeIf(SERVER_CODE::matches)

    private companion object {
        const val ADDRESS = "identitytoolkit.googleapis.com/v1/accounts:update"
        const val PASSWORD_PROVIDER = "password"
        const val TOO_MANY_REQUESTS = 429
        val SUCCESS = 200..299
        val CLIENT_ERRORS = 400..499
        val SERVER_CODE = Regex("[A-Z0-9_]+")
    }
}
