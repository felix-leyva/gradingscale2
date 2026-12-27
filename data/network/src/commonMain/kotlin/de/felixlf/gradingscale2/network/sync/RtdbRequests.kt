package de.felixlf.gradingscale2.network.sync

import arrow.core.Either
import arrow.core.left
import arrow.core.raise.either
import arrow.core.right
import de.felixlf.gradingscale2.entities.sync.transport.TransportError
import io.ktor.client.HttpClient
import io.ktor.client.plugins.timeout
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import io.ktor.http.isSuccess
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement

internal fun HttpRequestBuilder.authorize(idToken: String, limits: RequestLimits) {
    parameter("auth", idToken)
    timeout {
        requestTimeoutMillis = limits.requestMillis
        socketTimeoutMillis = limits.socketMillis
    }
}

internal suspend fun HttpClient.readJson(
    url: String,
    idToken: String,
    limits: RequestLimits,
    query: HttpRequestBuilder.() -> Unit = {},
): Either<TransportError, JsonElement> = either {
    val answer = attempt {
        val response: HttpResponse = get(url) {
            authorize(idToken, limits)
            query()
        }
        response.status to response.bodyAsText()
    } ?: raise(TransportError.Unreachable)
    val (status, body) = answer
    if (!status.isSuccess()) raise(transportErrorOf(status))
    parse(body) ?: raise(TransportError.BadAnswer)
}

/** Sends a write whose answer says nothing but whether it was taken. */
internal suspend fun written(request: suspend () -> HttpResponse): Either<TransportError, Unit> {
    val status = attempt { request().status }
    return when {
        status == null -> TransportError.Unreachable.left()
        status.isSuccess() -> Unit.right()
        else -> transportErrorOf(status).left()
    }
}

/** Of a status which is no success. */
internal fun transportErrorOf(status: HttpStatusCode): TransportError = when {
    status == HttpStatusCode.Unauthorized || status == HttpStatusCode.Forbidden -> TransportError.Refused
    status == HttpStatusCode.RequestTimeout || status == HttpStatusCode.TooManyRequests || status.value >= 500 ->
        TransportError.Unreachable
    else -> TransportError.BadAnswer
}

private fun parse(body: String): JsonElement? = try {
    Json.parseToJsonElement(body)
} catch (_: SerializationException) {
    null
}
