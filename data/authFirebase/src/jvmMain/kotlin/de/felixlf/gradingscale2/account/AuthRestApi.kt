package de.felixlf.gradingscale2.account

import arrow.core.Either
import arrow.core.flatMap
import arrow.core.left
import arrow.core.right
import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.forms.FormDataContent
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.Parameters
import io.ktor.http.content.OutgoingContent
import io.ktor.http.content.TextContent
import io.ktor.http.isSuccess
import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray

/** The Firebase Auth REST endpoints. Its client has no logging: requests carry passwords and tokens. */
internal class AuthRestApi(
    engine: HttpClientEngine,
    private val apiKey: String,
    private val language: String,
) {
    private val client = HttpClient(engine) { install(HttpTimeout) { requestTimeoutMillis = TIMEOUT_MILLIS } }
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun signUp(email: String, password: String): Either<AuthRestFailure, PasswordAuthResponse> =
        accounts("signUp", PasswordAuthResponse.serializer(), credentials(email, password))

    /** Without email and password the server creates an anonymous user. */
    suspend fun signUpAnonymously(): Either<AuthRestFailure, PasswordAuthResponse> =
        accounts("signUp", PasswordAuthResponse.serializer(), buildJsonObject { put("returnSecureToken", true) })

    suspend fun signInWithPassword(email: String, password: String): Either<AuthRestFailure, PasswordAuthResponse> =
        accounts("signInWithPassword", PasswordAuthResponse.serializer(), credentials(email, password))

    suspend fun lookup(idToken: String): Either<AuthRestFailure, LookupResponse.User> =
        accounts("lookup", LookupResponse.serializer(), buildJsonObject { put("idToken", idToken) })
            .flatMap { it.users.firstOrNull()?.right() ?: AuthRestErrors.unexpected("EMPTY_LOOKUP").left() }

    suspend fun addPassword(idToken: String, email: String, password: String): Either<AuthRestFailure, UpdateResponse> {
        val body = buildJsonObject {
            put("idToken", idToken)
            put("email", email)
            put("password", password)
            put("returnSecureToken", true)
        }
        return accounts("update", UpdateResponse.serializer(), body)
    }

    suspend fun removeProvider(idToken: String, providerId: String): Either<AuthRestFailure, UpdateResponse> {
        val body = buildJsonObject {
            put("idToken", idToken)
            putJsonArray("deleteProvider") { add(providerId) }
            put("returnSecureToken", true)
        }
        return accounts("update", UpdateResponse.serializer(), body)
    }

    /** Removes name and picture: an account keeps only its email (#279). */
    suspend fun removeProfile(idToken: String): Either<AuthRestFailure, Unit> {
        val body = buildJsonObject {
            put("idToken", idToken)
            putJsonArray("deleteAttribute") {
                add("DISPLAY_NAME")
                add("PHOTO_URL")
            }
        }
        return accounts("update", JsonObject.serializer(), body).map {}
    }

    /** Only a JSON object counts as success: nothing else may pass for a deleted account. */
    suspend fun delete(idToken: String): Either<AuthRestFailure, Unit> =
        accounts("delete", JsonObject.serializer(), buildJsonObject { put("idToken", idToken) }).map {}

    suspend fun sendVerificationEmail(idToken: String): Either<AuthRestFailure, Unit> = sendOobCode {
        put("requestType", "VERIFY_EMAIL")
        put("idToken", idToken)
    }

    suspend fun sendPasswordReset(email: String): Either<AuthRestFailure, Unit> = sendOobCode {
        put("requestType", "PASSWORD_RESET")
        put("email", email)
    }

    suspend fun refresh(refreshToken: String): Either<AuthRestFailure, TokenResponse> = post(
        url = TOKEN_URL,
        content = FormDataContent(
            Parameters.build {
                append("grant_type", "refresh_token")
                append("refresh_token", refreshToken)
            },
        ),
        answer = TokenResponse.serializer(),
    )

    private fun credentials(email: String, password: String): JsonObject = buildJsonObject {
        put("email", email)
        put("password", password)
        put("returnSecureToken", true)
    }

    private suspend fun sendOobCode(body: JsonObjectBuilder.() -> Unit): Either<AuthRestFailure, Unit> =
        accounts("sendOobCode", JsonElement.serializer(), buildJsonObject(body), locale = language).map {}

    private suspend fun <T> accounts(
        method: String,
        answer: DeserializationStrategy<T>,
        body: JsonObject,
        locale: String? = null,
    ): Either<AuthRestFailure, T> =
        post("$ACCOUNTS_URL:$method", TextContent(body.toString(), ContentType.Application.Json), answer, locale)

    private suspend fun <T> post(
        url: String,
        content: OutgoingContent,
        answer: DeserializationStrategy<T>,
        locale: String? = null,
    ): Either<AuthRestFailure, T> = Either.catch {
        val response = client.post(url) {
            parameter("key", apiKey)
            locale?.let { header("X-Firebase-Locale", it) }
            setBody(content)
        }
        val text = response.bodyAsText()
        if (response.status.isSuccess()) {
            json.decodeFromString(answer, text).right()
        } else {
            AuthRestErrors.rejected(response.status.value, text).left()
        }
    }.fold(ifLeft = { AuthRestErrors.failed(it).left() }, ifRight = { it })

    private companion object {
        const val ACCOUNTS_URL = "https://identitytoolkit.googleapis.com/v1/accounts"
        const val TOKEN_URL = "https://securetoken.googleapis.com/v1/token"
        const val TIMEOUT_MILLIS = 15_000L
    }
}
